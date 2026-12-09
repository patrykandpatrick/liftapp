package com.patrykandpatrick.liftapp.domain.target

import com.patrykandpatrick.liftapp.domain.exercise.ExerciseType
import com.patrykandpatrick.liftapp.domain.exercise.FatigueCost
import com.patrykandpatrick.liftapp.domain.muscle.Muscle
import com.patrykandpatrick.liftapp.domain.muscle.MuscleVolume
import com.patrykandpatrick.liftapp.domain.muscle.VolumeBand
import com.patrykandpatrick.liftapp.domain.plan.Plan
import com.patrykandpatrick.liftapp.domain.routine.RoutineExerciseItem
import javax.inject.Inject

/**
 * What a plan asks of the lifter at its heaviest: the muscles its weeks take past what most lifters
 * recover from, the muscles it trains directly but too little to hold on to, and the days that
 * stack too much high-cost work into one session.
 *
 * It reads either the sets a set of [GenerationParameters] would write, before any target exists,
 * or the targets a plan holds now, hand edits included. Warn, never block — a lifter who knows they
 * recover from more, or wants less, is free to keep it.
 */
class CheckPlanVolumeUseCase @Inject constructor(private val generate: TargetGenerator) {

    /**
     * Runs the [TargetGenerator] itself, so the warning is about exactly the sets it would write.
     */
    operator fun invoke(plan: Plan, parameters: GenerationParameters): PlanVolumeCheck =
        check(plan, generate(plan, parameters, parameters.cyclesToCheck()))

    /** [targets] for exercises no longer in [plan] are left out, as they are not trained. */
    fun check(plan: Plan, targets: List<ExerciseTarget>): PlanVolumeCheck {
        val exercises = plan.routines.flatMap { it.exercises }.associateBy(RoutineExerciseItem::id)
        val trained = targets.filter { target ->
            exercises[target.exerciseID]?.let { it.type != ExerciseType.Cardio } == true
        }

        val weeklyByCycle =
            trained.groupBy(ExerciseTarget::cycleIndex).values.map { cycle ->
                cycle
                    .fold(MuscleVolume.Empty) { volume, target ->
                        volume +
                            MuscleVolume.of(
                                sets = target.setCount,
                                muscles = exercises.getValue(target.exerciseID),
                            )
                    }
                    .perWeekOfCycle(plan.items.size.toLong())
            }

        fun peakOf(muscle: Muscle) = weeklyByCycle.maxOfOrNull { it.wholeSetsOf(muscle) } ?: 0

        val overloadedMuscles =
            Muscle.entries
                .map { MusclePeak(it, peakOf(it)) }
                .filter { VolumeBand.of(it.weeklySets.toDouble()) == VolumeBand.Maximum }
                .sortedByDescending(MusclePeak::weeklySets)

        val trainedDirectly =
            trained.flatMap { exercises.getValue(it.exerciseID).primaryMuscles }.toSet()
        val underTrainedMuscles =
            trainedDirectly
                .map { MusclePeak(it, peakOf(it)) }
                .filter { VolumeBand.of(it.weeklySets.toDouble()) == VolumeBand.BelowMaintenance }
                .sortedBy(MusclePeak::weeklySets)

        val heavyDays =
            trained.groupBy(ExerciseTarget::planItemOrderIndex).mapNotNull { (dayIndex, dayTargets)
                ->
                val peak =
                    dayTargets.groupBy(ExerciseTarget::cycleIndex).values.maxOf { day ->
                        day.sumOf { highCostSets(it, exercises) }
                    }
                val routine = (plan.items.getOrNull(dayIndex) as? Plan.Item.Routine)?.routine
                HeavyDay(routine?.name.orEmpty(), peak).takeIf { peak > HIGH_COST_SETS_PER_SESSION }
            }

        return PlanVolumeCheck(overloadedMuscles, underTrainedMuscles, heavyDays)
    }

    private fun highCostSets(
        target: ExerciseTarget,
        exercises: Map<Long, RoutineExerciseItem>,
    ): Int =
        if (exercises[target.exerciseID]?.fatigueCost == FatigueCost.High) target.setCount else 0

    /**
     * Every block repeats the first, so its heaviest week is the plan's. A plan with no deloads is
     * one block, whose sets only ever grow, so its last cycle is the heaviest and the rest need not
     * be written out.
     */
    private fun GenerationParameters.cyclesToCheck(): IntRange {
        val blockLength = mesocycle.length?.takeIf { it > 0 }
        return if (blockLength != null) 0 until minOf(cycleCount, blockLength)
        else (cycleCount - 1).coerceAtLeast(0)..(cycleCount - 1).coerceAtLeast(0)
    }

    companion object {
        /**
         * Ten hard sets of squats and hinges — two of them at five sets each — is about where a
         * session's later sets start being done tired. A judgement call, not a landmark, which is
         * why it only ever warns.
         */
        const val HIGH_COST_SETS_PER_SESSION = 10
    }
}

data class PlanVolumeCheck(
    val overloadedMuscles: List<MusclePeak>,
    /**
     * Muscles an exercise trains as its main one, which the plan still leaves under maintenance.
     */
    val underTrainedMuscles: List<MusclePeak>,
    val heavyDays: List<HeavyDay>,
) {
    val isEmpty: Boolean
        get() = overloadedMuscles.isEmpty() && underTrainedMuscles.isEmpty() && heavyDays.isEmpty()
}

/** [weeklySets] is the muscle's heaviest week, as a weekly rate. */
data class MusclePeak(val muscle: Muscle, val weeklySets: Int)

/** [highCostSets] is the most the day asks of high-cost lifts in any one session. */
data class HeavyDay(val routineName: String, val highCostSets: Int)
