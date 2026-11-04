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
 * What a plan would ask of the lifter at its heaviest, checked against the parameters before any
 * target is written: the muscles its ramp takes past what most lifters recover from, and the days
 * that stack too much high-cost work into one session.
 *
 * It runs the [TargetGenerator] itself, so the warning is about exactly the sets that would be
 * written. Warn, never block — a lifter who knows they recover from more is free to keep it.
 */
class CheckPlanVolumeUseCase @Inject constructor(private val generate: TargetGenerator) {

    operator fun invoke(plan: Plan, parameters: GenerationParameters): PlanVolumeCheck {
        val exercises = plan.routines.flatMap { it.exercises }.associateBy(RoutineExerciseItem::id)
        val targets = generate(plan, parameters.throughFirstBlock())

        val weeklyByCycle =
            targets.groupBy(ExerciseTarget::cycleIndex).values.map { cycle ->
                cycle
                    .fold(MuscleVolume.Empty) { volume, target ->
                        val exercise = exercises[target.exerciseID]
                        // Cardio credits no sets, the same as it does when logged.
                        if (exercise == null || exercise.type == ExerciseType.Cardio) {
                            volume
                        } else {
                            volume + MuscleVolume.of(sets = target.setCount, muscles = exercise)
                        }
                    }
                    .perWeekOfCycle(plan.items.size.toLong())
            }

        val overloadedMuscles =
            Muscle.entries
                .mapNotNull { muscle ->
                    val peak = weeklyByCycle.maxOfOrNull { it.wholeSetsOf(muscle) } ?: 0
                    MusclePeak(muscle, peak).takeIf {
                        VolumeBand.of(peak.toDouble()) == VolumeBand.Maximum
                    }
                }
                .sortedByDescending(MusclePeak::weeklySets)

        val heavyDays =
            targets.groupBy(ExerciseTarget::planItemOrderIndex).mapNotNull { (dayIndex, dayTargets)
                ->
                val peak =
                    dayTargets.groupBy(ExerciseTarget::cycleIndex).values.maxOf { day ->
                        day.sumOf { highCostSets(it, exercises) }
                    }
                val routine = (plan.items[dayIndex] as? Plan.Item.Routine)?.routine
                HeavyDay(routine?.name.orEmpty(), peak).takeIf { peak > HIGH_COST_SETS_PER_SESSION }
            }

        return PlanVolumeCheck(overloadedMuscles, heavyDays)
    }

    private fun highCostSets(
        target: ExerciseTarget,
        exercises: Map<Long, RoutineExerciseItem>,
    ): Int =
        if (exercises[target.exerciseID]?.fatigueCost == FatigueCost.High) target.setCount else 0

    /**
     * Every block repeats the first, so its heaviest week is the plan's. A plan with no deloads is
     * one block and has to be read whole.
     */
    private fun GenerationParameters.throughFirstBlock(): GenerationParameters {
        val blockLength = mesocycle.length?.takeIf { it > 0 } ?: return this
        return copy(cycleCount = minOf(cycleCount, blockLength))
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

data class PlanVolumeCheck(val overloadedMuscles: List<MusclePeak>, val heavyDays: List<HeavyDay>)

/** [weeklySets] is the muscle's heaviest week, as a weekly rate. */
data class MusclePeak(val muscle: Muscle, val weeklySets: Int)

/** [highCostSets] is the most the day asks of high-cost lifts in any one session. */
data class HeavyDay(val routineName: String, val highCostSets: Int)
