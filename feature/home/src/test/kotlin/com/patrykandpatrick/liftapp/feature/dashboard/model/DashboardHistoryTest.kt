package com.patrykandpatrick.liftapp.feature.dashboard.model

import com.patrykandpatrick.liftapp.domain.exercise.ExerciseType
import com.patrykandpatrick.liftapp.domain.exerciseset.OneRepMaxCalculator
import com.patrykandpatrick.liftapp.domain.model.Name
import com.patrykandpatrick.liftapp.domain.plan.ActivePlan
import com.patrykandpatrick.liftapp.domain.plan.Plan
import com.patrykandpatrick.liftapp.domain.routine.RoutineWithExercises
import com.patrykandpatrick.liftapp.domain.unit.MassUnit
import com.patrykandpatrick.liftapp.domain.workout.ExerciseSet
import com.patrykandpatrick.liftapp.domain.workout.Workout
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class DashboardHistoryTest {

    private fun statisticsOf(
        vararg workouts: Workout,
        today: LocalDate = WEDNESDAY,
        activePlan: Pair<ActivePlan, Plan>? = null,
    ): DashboardStatistics =
        DashboardHistory(
                workouts = workouts.toList(),
                today = today,
                weekStart = MONDAY,
                massUnit = MassUnit.Kilograms,
                convertMass = { from, value -> from.toKilograms(value) },
                activePlan = activePlan,
            )
            .statistics()

    @Test
    fun `Change compares with last week only up to the same weekday`() {
        val statistics =
            statisticsOf(
                workout(MONDAY, sets = listOf(set(110.0, reps = 5))),
                workout(MONDAY.minusWeeks(1), sets = listOf(set(100.0, reps = 5))),
                // Last Thursday is after the weekday today is, so it is left out of the comparison.
                workout(MONDAY.minusWeeks(1).plusDays(3), sets = listOf(set(100.0, reps = 5))),
            )

        val change = assertNotNull(statistics.change)
        assertEquals(0.1, change.volume!!, 1e-9)
        assertEquals(0.0, change.reps!!, 1e-9)
        assertEquals(0, change.workouts)
    }

    @Test
    fun `There is no change before the week's first workout`() {
        val statistics = statisticsOf(workout(MONDAY.minusWeeks(1)))

        assertNull(statistics.change)
    }

    @Test
    fun `There is no change without a week of history`() {
        val statistics = statisticsOf(workout(MONDAY))

        assertNull(statistics.change)
    }

    @Test
    fun `A ratio is left out where last week had nothing to compare against`() {
        val statistics = statisticsOf(workout(MONDAY), workout(MONDAY.minusWeeks(2)))

        val change = assertNotNull(statistics.change)
        assertNull(change.volume)
        assertEquals(1, change.workouts)
    }

    @Test
    fun `Beating an earlier estimated one-rep max is a record`() {
        val statistics =
            statisticsOf(
                workout(MONDAY.minusWeeks(3), sets = listOf(set(100.0, reps = 5))),
                workout(MONDAY, sets = listOf(set(100.0, reps = 6))),
            )

        val record = statistics.records.single()
        assertEquals(PersonalRecord.Kind.EstimatedOneRepMax, record.kind)
        assertEquals(oneRepMax(100.0, 6), record.value, 1e-9)
        assertEquals(oneRepMax(100.0, 6) - oneRepMax(100.0, 5), record.gain, 1e-9)
    }

    @Test
    fun `A heavier set that does not raise the estimate is a weight record`() {
        val statistics =
            statisticsOf(
                workout(MONDAY.minusWeeks(3), sets = listOf(set(100.0, reps = 10))),
                workout(MONDAY, sets = listOf(set(102.5, reps = 1))),
            )

        val record = statistics.records.single()
        assertEquals(PersonalRecord.Kind.HeaviestWeight, record.kind)
        assertEquals(2.5, record.gain, 1e-9)
    }

    @Test
    fun `An exercise done for the first time sets no record`() {
        val statistics = statisticsOf(workout(MONDAY, sets = listOf(set(100.0, reps = 5))))

        assertTrue(statistics.records.isEmpty())
    }

    @Test
    fun `An incomplete set sets no record`() {
        val statistics =
            statisticsOf(
                workout(MONDAY.minusWeeks(3), sets = listOf(set(100.0, reps = 5))),
                workout(MONDAY, sets = listOf(set(120.0, reps = 0))),
            )

        assertTrue(statistics.records.isEmpty())
    }

    @Test
    fun `The streak counts consecutive weeks that met the target, this week once it is met`() {
        val statistics =
            statisticsOf(
                workout(MONDAY),
                workout(MONDAY.minusWeeks(1)),
                workout(MONDAY.minusWeeks(2)),
                // A gap, then an older run that is longer.
                workout(MONDAY.minusWeeks(4)),
                workout(MONDAY.minusWeeks(5)),
                workout(MONDAY.minusWeeks(6)),
                workout(MONDAY.minusWeeks(7)),
            )

        val consistency = assertNotNull(statistics.consistency)
        assertEquals(3, consistency.currentStreak)
        assertEquals(4, consistency.bestStreak)
        assertEquals(1, consistency.weeklyTarget)
    }

    @Test
    fun `An unmet week does not end a streak until it is over`() {
        val statistics = statisticsOf(workout(MONDAY.minusWeeks(1)), workout(MONDAY.minusWeeks(2)))

        assertEquals(2, statistics.consistency?.currentStreak)
    }

    @Test
    fun `With a plan, a week has to hold the plan's workouts to count`() {
        val plan =
            plan(
                routine(1),
                Plan.Item.Rest,
                routine(2),
                Plan.Item.Rest,
                routine(3),
                Plan.Item.Rest,
                Plan.Item.Rest,
            )
        val statistics =
            statisticsOf(
                workout(MONDAY.minusWeeks(1)),
                workout(MONDAY.minusWeeks(1).plusDays(2)),
                workout(MONDAY.minusWeeks(1).plusDays(4)),
                workout(MONDAY.minusWeeks(2)),
                activePlan = ActivePlan(plan.id, MONDAY.minusWeeks(4), cycleCount = 8) to plan,
            )

        val consistency = assertNotNull(statistics.consistency)
        assertEquals(3, consistency.weeklyTarget)
        assertTrue(consistency.isTargetFromPlan)
        assertEquals(1, consistency.currentStreak)
    }

    @Test
    fun `Starting a plan does not raise the target of the weeks before it`() {
        val plan =
            plan(
                routine(1),
                routine(2),
                routine(3),
                routine(4),
                Plan.Item.Rest,
                Plan.Item.Rest,
                Plan.Item.Rest,
            )
        val statistics =
            statisticsOf(
                workout(MONDAY.minusWeeks(1)),
                workout(MONDAY.minusWeeks(2)),
                // Started on Wednesday, so this week holds four routine days, Wednesday to
                // Saturday.
                activePlan = ActivePlan(plan.id, WEDNESDAY, cycleCount = 4) to plan,
            )

        val consistency = assertNotNull(statistics.consistency)
        assertEquals(2, consistency.currentStreak)
        assertEquals(4, consistency.weeklyTarget)
    }

    @Test
    fun `A plan that has ended sets no target`() {
        val plan =
            plan(
                routine(1),
                routine(2),
                routine(3),
                Plan.Item.Rest,
                Plan.Item.Rest,
                Plan.Item.Rest,
                Plan.Item.Rest,
            )
        val statistics =
            statisticsOf(
                workout(MONDAY.minusWeeks(1)),
                activePlan = ActivePlan(plan.id, MONDAY.minusWeeks(10), cycleCount = 4) to plan,
            )

        val consistency = assertNotNull(statistics.consistency)
        assertEquals(1, consistency.weeklyTarget)
        assertEquals(false, consistency.isTargetFromPlan)
    }

    @Test
    fun `There is no consistency card without a workout in its weeks`() {
        assertNull(statisticsOf(workout(MONDAY.minusWeeks(20))).consistency)
    }

    @Test
    fun `The heatmap grades days against the busiest and marks the days to come`() {
        val statistics =
            statisticsOf(
                workout(MONDAY, sets = List(8) { set(50.0, reps = 5) }),
                workout(MONDAY.plusDays(1), sets = List(2) { set(50.0, reps = 5) }),
            )

        val consistency = assertNotNull(statistics.consistency)
        val thisWeek = consistency.dayLevels.takeLast(7)
        assertEquals(listOf(4, 1, 0, -1, -1, -1, -1), thisWeek)
        assertEquals(16 * 7, consistency.dayLevels.size)
    }

    @Test
    fun `Block progress reports the cycle, sessions and misses in the current block`() {
        val plan =
            plan(
                routine(1),
                Plan.Item.Rest,
                routine(2),
                Plan.Item.Rest,
                Plan.Item.Rest,
                Plan.Item.Rest,
                Plan.Item.Rest,
            )
        val statistics =
            statisticsOf(
                workout(MONDAY.minusWeeks(1), routineID = 1),
                workout(MONDAY.minusWeeks(1).plusDays(2), routineID = 2),
                // This week's Monday was done; Wednesday is today and not yet missed.
                workout(MONDAY, routineID = 1),
                // Last block's workouts belong to another block.
                workout(MONDAY.minusWeeks(5), routineID = 1),
                activePlan =
                    ActivePlan(
                        plan.id,
                        MONDAY.minusWeeks(6),
                        cycleCount = 10,
                        deloadEveryCycles = 5,
                    ) to plan,
            )

        val progress = assertNotNull(statistics.blockProgress)
        assertEquals(2, progress.cycleNumber)
        assertEquals(5, progress.cycleCount)
        assertTrue(progress.isWeekly)
        assertEquals(5, progress.deloadCycleNumber)
        assertEquals(3, progress.completedSessions)
        assertEquals(10, progress.plannedSessions)
        assertEquals(0, progress.missedSessions)
        assertEquals(listOf(1f, 0.5f, 0f, 0f, 0f), progress.cycleProgress)
    }

    @Test
    fun `A routine day that passed without a workout is missed`() {
        val plan =
            plan(
                routine(1),
                routine(2),
                Plan.Item.Rest,
                Plan.Item.Rest,
                Plan.Item.Rest,
                Plan.Item.Rest,
                Plan.Item.Rest,
            )
        val statistics =
            statisticsOf(activePlan = ActivePlan(plan.id, MONDAY, cycleCount = 4) to plan)

        assertEquals(2, statistics.blockProgress?.missedSessions)
    }

    @Test
    fun `Change is hidden in a deload week`() {
        val plan =
            plan(
                routine(1),
                Plan.Item.Rest,
                Plan.Item.Rest,
                Plan.Item.Rest,
                Plan.Item.Rest,
                Plan.Item.Rest,
                Plan.Item.Rest,
            )
        val statistics =
            statisticsOf(
                workout(MONDAY),
                workout(MONDAY.minusWeeks(1)),
                activePlan =
                    ActivePlan(
                        plan.id,
                        MONDAY.minusWeeks(4),
                        cycleCount = 5,
                        deloadEveryCycles = 5,
                    ) to plan,
            )

        assertNull(statistics.change)
        assertEquals(true, statistics.blockProgress?.isDeload)
    }

    @Test
    fun `The planned workout count is this week's routine days`() {
        val plan = plan(routine(1), Plan.Item.Rest, routine(2))
        val statistics =
            statisticsOf(activePlan = ActivePlan(plan.id, MONDAY, cycleCount = 4) to plan)

        // A three-day plan lands its routines on Monday, Wednesday, Thursday, Saturday and Sunday.
        assertEquals(5, statistics.plannedWorkouts)
    }

    @Test
    fun `A strength trend needs three weeks and follows the weekly best`() {
        val statistics =
            statisticsOf(
                workout(MONDAY.minusWeeks(2), exerciseID = 1, sets = listOf(set(100.0, reps = 1))),
                workout(
                    MONDAY.minusWeeks(2).plusDays(2),
                    exerciseID = 1,
                    sets = listOf(set(90.0, reps = 1)),
                ),
                workout(MONDAY.minusWeeks(1), exerciseID = 1, sets = listOf(set(105.0, reps = 1))),
                workout(MONDAY, exerciseID = 1, sets = listOf(set(110.0, reps = 1))),
                workout(MONDAY.minusWeeks(1), exerciseID = 2, sets = listOf(set(50.0, reps = 1))),
                workout(MONDAY, exerciseID = 2, sets = listOf(set(55.0, reps = 1))),
            )

        val trend = statistics.strengthTrends.single()
        assertEquals(1, trend.exerciseID)
        assertEquals(listOf(100.0, 105.0, 110.0), trend.values)
        assertEquals(0.1, trend.change, 1e-9)
    }

    @Test
    fun `Weekly sets count completed sets and are empty without any`() {
        val statistics =
            statisticsOf(
                workout(
                    MONDAY,
                    sets = listOf(set(50.0, reps = 5), set(50.0, reps = 0)),
                ),
                workout(MONDAY.minusWeeks(7), sets = listOf(set(50.0, reps = 5))),
            )

        assertEquals(8, statistics.weeklySets.size)
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 0, 1), statistics.weeklySets.map { it.sets })
        assertTrue(statistics.weeklySets.last().isCurrent)
        assertTrue(statisticsOf(workout(MONDAY)).weeklySets.isEmpty())
    }

    private companion object {
        val MONDAY: LocalDate = LocalDate.of(2026, 7, 20)
        val WEDNESDAY: LocalDate = LocalDate.of(2026, 7, 22)

        fun oneRepMax(weight: Double, reps: Int) =
            OneRepMaxCalculator.getOneRepMax(weight, reps, MassUnit.Kilograms)

        /** Zero reps is how a set that was never completed looks. */
        fun set(weight: Double, reps: Int) =
            ExerciseSet.Weight(weight = weight, reps = reps, weightUnit = MassUnit.Kilograms)

        fun workout(
            date: LocalDate,
            routineID: Long = 0,
            exerciseID: Long = 0,
            sets: List<ExerciseSet> = emptyList(),
        ): Workout {
            val start = date.atTime(10, 0)
            return Workout(
                id = 0,
                routineID = routineID,
                name = "Workout",
                startDate = start,
                endDate = start.plusHours(1),
                notes = "",
                exercises =
                    listOf(
                        Workout.Exercise(
                            id = exerciseID,
                            name = Name.Raw("Exercise $exerciseID"),
                            exerciseType = ExerciseType.Weight,
                            mainMuscles = emptyList(),
                            secondaryMuscles = emptyList(),
                            tertiaryMuscles = emptyList(),
                            goal = Workout.Goal.default,
                            sets = sets,
                        )
                    ),
            )
        }

        fun plan(vararg items: Plan.Item) =
            Plan(id = 1, name = null, description = "", items = items.toList())

        fun routine(id: Long) =
            Plan.Item.Routine(
                RoutineWithExercises(
                    id = id,
                    name = "Routine $id",
                    items = emptyList(),
                    primaryMuscles = emptyList(),
                    secondaryMuscles = emptyList(),
                    tertiaryMuscles = emptyList(),
                )
            )
    }
}
