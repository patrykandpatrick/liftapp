package com.patrykandpatrick.liftapp.domain.target

import com.patrykandpatrick.liftapp.domain.exercise.ExerciseRole
import com.patrykandpatrick.liftapp.domain.exercise.ExerciseType
import com.patrykandpatrick.liftapp.domain.exercise.FatigueCost
import com.patrykandpatrick.liftapp.domain.muscle.Muscle
import com.patrykandpatrick.liftapp.domain.plan.Plan
import com.patrykandpatrick.liftapp.domain.routine.RoutineExerciseItem
import com.patrykandpatrick.liftapp.domain.routine.RoutineItemType
import com.patrykandpatrick.liftapp.domain.routine.RoutineItemWithExercises
import com.patrykandpatrick.liftapp.domain.routine.RoutineWithExercises
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CheckPlanVolumeUseCaseTest {

    private val check = CheckPlanVolumeUseCase(TargetGenerator())

    @Test
    fun `A ramp that takes a muscle past twenty sets a week is reported at its peak`() {
        // Three chest exercises, a seven-day cycle: 9 sets in the first week, 9 more each cycle.
        val plan = weeklyPlan(listOf(press(1), press(2), press(3)))

        val result = check(plan, parameters(cycleCount = 3, setsAddedPerCycle = 3))

        assertEquals(listOf(MusclePeak(Muscle.Chest, 27)), result.overloadedMuscles)
    }

    @Test
    fun `A modest ramp is not reported`() {
        val plan = weeklyPlan(listOf(press(1), press(2)))

        val result = check(plan, parameters(cycleCount = 4, setsAddedPerCycle = 1))

        assertTrue(result.overloadedMuscles.isEmpty())
    }

    @Test
    fun `A cycle shorter than a week is read as the weekly rate it repeats at`() {
        // Six sets in a three-day cycle is fourteen a week.
        val plan = weeklyPlan(listOf(press(1), press(2)), restDays = 2)

        val result = check(plan, parameters(cycleCount = 1, baseSetCount = 3))

        assertTrue(result.overloadedMuscles.isEmpty())

        val heavier = check(plan, parameters(cycleCount = 1, baseSetCount = 5))

        assertEquals(listOf(MusclePeak(Muscle.Chest, 23)), heavier.overloadedMuscles)
    }

    @Test
    fun `A deload week is never the peak, and later blocks repeat the first`() {
        val plan = weeklyPlan(listOf(press(1), press(2)))

        val result =
            check(
                plan,
                parameters(cycleCount = 12, setsAddedPerCycle = 3, mesocycle = Mesocycle(4)),
            )

        // 6, 12, 18 then a deload: the third week is the heaviest of every block.
        assertTrue(result.overloadedMuscles.isEmpty())
    }

    @Test
    fun `A day stacking too many high-cost sets is reported`() {
        val plan = weeklyPlan(listOf(hinge(1), hinge(2), hinge(3)))

        val result = check(plan, parameters(cycleCount = 2, baseSetCount = 4))

        assertEquals(listOf(HeavyDay("Pull", 12)), result.heavyDays)
    }

    @Test
    fun `High-cost sets under the line are not reported`() {
        val plan = weeklyPlan(listOf(hinge(1), hinge(2)))

        val result = check(plan, parameters(cycleCount = 1, baseSetCount = 4))

        assertTrue(result.heavyDays.isEmpty())
    }

    private fun parameters(
        cycleCount: Int,
        baseSetCount: Int = TargetDefaults.SET_COUNT,
        setsAddedPerCycle: Int = 0,
        mesocycle: Mesocycle = Mesocycle.Continuous,
    ) =
        GenerationParameters(
            intent = TrainingIntent.Hypertrophy,
            cycleCount = cycleCount,
            baseSetCount = baseSetCount,
            mesocycle = mesocycle,
            setsAddedPerCycle = setsAddedPerCycle,
        )

    private fun press(id: Long) =
        RoutineExerciseItem(
            id = id,
            name = "Press $id",
            muscles = "Chest",
            type = ExerciseType.Weight,
            role = ExerciseRole.SecondaryCompound,
            primaryMuscles = listOf(Muscle.Chest),
        )

    private fun hinge(id: Long) =
        RoutineExerciseItem(
            id = id,
            name = "Hinge $id",
            muscles = "Hamstrings",
            type = ExerciseType.Weight,
            role = ExerciseRole.SecondaryCompound,
            fatigueCost = FatigueCost.High,
            primaryMuscles = listOf(Muscle.Hamstrings),
        )

    /** One training day followed by enough rest days to make a seven-day cycle by default. */
    private fun weeklyPlan(exercises: List<RoutineExerciseItem>, restDays: Int = 6): Plan =
        Plan(
            id = 1L,
            name = "Plan",
            description = "",
            items =
                listOf(
                    Plan.Item.Routine(
                        RoutineWithExercises(
                            id = 1L,
                            name =
                                if (exercises.first().fatigueCost == FatigueCost.High) "Pull"
                                else "Push",
                            items =
                                exercises.mapIndexed { index, exercise ->
                                    RoutineItemWithExercises(
                                        id = index.toLong(),
                                        type = RoutineItemType.Exercise,
                                        exercises = listOf(exercise),
                                    )
                                },
                            primaryMuscles = emptyList(),
                            secondaryMuscles = emptyList(),
                            tertiaryMuscles = emptyList(),
                        )
                    )
                ) + List(restDays) { Plan.Item.Rest },
        )
}
