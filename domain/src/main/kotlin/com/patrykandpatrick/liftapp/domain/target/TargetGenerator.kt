package com.patrykandpatrick.liftapp.domain.target

import com.patrykandpatrick.liftapp.domain.exercise.FatigueCost
import com.patrykandpatrick.liftapp.domain.plan.Plan
import com.patrykandpatrick.liftapp.domain.routine.RoutineExerciseItem
import com.patrykandpatrick.liftapp.domain.workout.ExerciseSet
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * Writes out a whole plan's prescription: one [ExerciseTarget] per (cycle, day, exercise).
 *
 * Everything is generated and stored rather than derived on read, exactly as the schedule already
 * materialises one row per date. That is what makes every cell editable afterwards without any
 * merge logic — an edited target is simply the row that is there.
 *
 * Two things ramp across a block, and only these two, because the reference is emphatic that
 * complex periodization does not change outcomes:
 *
 * - **RIR ramps down**, from [GenerationParameters.startingRir] to the bottom of the role's band.
 *   Early cycles buy volume cheaply; the last extracts the most stimulus before a reset.
 * - **Set count ramps up** by the sets the user chose to add each accumulating cycle — the MEV →
 *   MRV climb — and more slowly for a lift that costs more to recover from.
 *
 * Both read [Mesocycle], so a block that ends in a deload starts the next one over rather than
 * ramping straight through. The deload itself is the reference's composition: sets roughly halved,
 * RIR raised well clear of failure, the same days kept, and never nothing.
 */
class TargetGenerator @Inject constructor() {

    /**
     * [cycles] narrows what is written to some of the plan's cycles. Each target still reads the
     * whole of [parameters], so it comes out exactly as it would in a full run; the volume check
     * uses this to look at the heaviest cycles without writing out the rest.
     */
    operator fun invoke(
        plan: Plan,
        parameters: GenerationParameters,
        cycles: Iterable<Int> = 0 until parameters.cycleCount,
    ): List<ExerciseTarget> = buildList {
        cycles.forEach { cycleIndex ->
            plan.items.forEachIndexed { itemOrderIndex, item ->
                val routine = (item as? Plan.Item.Routine)?.routine ?: return@forEachIndexed
                routine.exercises
                    .distinctBy { it.id }
                    .forEach { exercise ->
                        add(
                            target(
                                exercise = exercise,
                                planID = plan.id,
                                cycleIndex = cycleIndex,
                                itemOrderIndex = itemOrderIndex,
                                parameters = parameters,
                            )
                        )
                    }
            }
        }
    }

    private fun target(
        exercise: RoutineExerciseItem,
        planID: Long,
        cycleIndex: Int,
        itemOrderIndex: Int,
        parameters: GenerationParameters,
    ): ExerciseTarget {
        val prescription = TargetPrescriptions.of(exercise.type, exercise.role, parameters.intent)
        val isDeload = parameters.mesocycle.isDeload(cycleIndex)
        val position = parameters.mesocycle.accumulationPosition(cycleIndex, parameters.cycleCount)
        val accumulatedSets = setCountFor(position, parameters, exercise.fatigueCost)
        val set =
            prescription
                .setTarget(
                    rir =
                        prescription.rirRange?.let { range ->
                            if (isDeload) deloadRir(range) else rirFor(position, range, parameters)
                        }
                )
                .let {
                    if (exercise.fatigueCost == FatigueCost.High) it.withHighFatigueReps() else it
                }
        return ExerciseTarget(
            planID = planID,
            cycleIndex = cycleIndex,
            planItemOrderIndex = itemOrderIndex,
            exerciseID = exercise.id,
            sets = List(if (isDeload) deloadSets(accumulatedSets) else accumulatedSets) { set },
            restTime = prescription.restTime,
        )
    }

    /**
     * Evenly spaced from the declared start down to the bottom of the role's band, so a block of
     * four starting at 3 reads 3, 2, 2, 1 rather than bottoming out in its second week.
     *
     * A start already at or below the band's floor is left alone: the user asked for hard sets from
     * the first week, and a ramp that raised RIR to get somewhere to fall from would be inventing
     * easier work than was asked for.
     */
    private fun rirFor(
        position: AccumulationPosition,
        rirRange: IntRange,
        parameters: GenerationParameters,
    ): Int {
        val floor = rirRange.first
        val start = parameters.startingRir
        if (start <= floor || position.length <= 1) return minOf(start, rirRange.last)
        return (start - position.progress * (start - floor)).roundToInt().coerceAtLeast(floor)
    }

    /**
     * Well clear of failure — the reference's "raise RIR by two or three" read against the bottom
     * of the band, capped at the highest value a lifter can report.
     */
    private fun deloadRir(rirRange: IntRange): Int =
        (rirRange.first + DELOAD_RIR_INCREASE).coerceAtMost(ExerciseSet.RIR_RANGE.last)

    /**
     * Half of what the week before asked for, rounded up — the reference's "cut sets by roughly
     * half", read against the volume actually being carried into the deload.
     *
     * The reference's own worked example undercuts the rule — it ramps 10 → 20 and deloads to about
     * 6 rather than 10 — but the halving rule is the one stated, and the week is lighter
     * regardless: the load comes down and [deloadRir] backs the effort well off failure.
     *
     * Never none: reduced training preserves adaptation where stopping does not.
     */
    private fun deloadSets(accumulatedSets: Int): Int = ((accumulatedSets + 1) / 2).coerceAtLeast(1)

    /**
     * The base count plus [GenerationParameters.setsAddedPerCycle] for every accumulating cycle
     * before this one. A deload reads the last accumulating cycle's count, not one past it.
     *
     * A high-cost lift grows at half the rate, so the extra sets of a block land where recovery can
     * afford them. The reference states the climb per muscle rather than per exercise, and this
     * cannot see two exercises sharing a muscle; the volume check warns where that adds up too far.
     */
    private fun setCountFor(
        position: AccumulationPosition,
        parameters: GenerationParameters,
        fatigueCost: FatigueCost,
    ): Int {
        val added = minOf(position.index, position.length - 1) * parameters.setsAddedPerCycle
        return parameters.baseSetCount + if (fatigueCost == FatigueCost.High) added / 2 else added
    }

    private fun SetTarget.withHighFatigueReps(): SetTarget =
        copy(
            minReps = minOf(minReps, HIGH_FATIGUE_MAX_REPS),
            maxReps = minOf(maxReps, HIGH_FATIGUE_MAX_REPS),
        )

    private companion object {
        /** The reference's "+2–3 RIR"; the top of that, because a deload should be unmistakable. */
        const val DELOAD_RIR_INCREASE = 3

        /**
         * Past ten, a set of a heavy squat or hinge ends on breathing and technique before the
         * muscles it is meant to train — five sets of fifteen deadlifts is the case this rules out.
         */
        const val HIGH_FATIGUE_MAX_REPS = 10
    }
}

/**
 * What the plan's author chose, as opposed to what the tables know.
 *
 * [startingRir] is the top of the mesocycle ramp. Three is the reference's figure and the honest
 * default: it leaves room to tighten for three or four more cycles before the sets are all-out.
 */
data class GenerationParameters(
    val intent: TrainingIntent,
    val cycleCount: Int,
    val startingRir: Int = DEFAULT_STARTING_RIR,
    val baseSetCount: Int = TargetDefaults.SET_COUNT,
    val mesocycle: Mesocycle = Mesocycle.Continuous,
    val setsAddedPerCycle: Int = DEFAULT_SETS_ADDED_PER_CYCLE,
) {
    companion object {
        const val DEFAULT_STARTING_RIR = 3

        /** One a cycle is the bottom of the reference's "one to three sets a week". */
        const val DEFAULT_SETS_ADDED_PER_CYCLE = 1

        val setsAddedPerCycleOptions = 0..3
    }
}
