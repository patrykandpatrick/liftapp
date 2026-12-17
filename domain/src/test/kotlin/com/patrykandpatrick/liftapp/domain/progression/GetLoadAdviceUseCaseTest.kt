package com.patrykandpatrick.liftapp.domain.progression

import com.patrykandpatrick.liftapp.domain.exercise.ExerciseType
import com.patrykandpatrick.liftapp.domain.exercise.FatigueCost
import com.patrykandpatrick.liftapp.domain.exerciseset.ExerciseSetGroup
import com.patrykandpatrick.liftapp.domain.model.Name
import com.patrykandpatrick.liftapp.domain.muscle.Muscle
import com.patrykandpatrick.liftapp.domain.plan.ActivePlan
import com.patrykandpatrick.liftapp.domain.plan.GetActivePlanUseCase
import com.patrykandpatrick.liftapp.domain.plan.GetPlanUseCase
import com.patrykandpatrick.liftapp.domain.plan.Plan
import com.patrykandpatrick.liftapp.domain.target.ExerciseTarget
import com.patrykandpatrick.liftapp.domain.target.SetTarget
import com.patrykandpatrick.liftapp.domain.unit.MassUnit
import com.patrykandpatrick.liftapp.domain.workout.ExerciseSet
import com.patrykandpatrick.liftapp.domain.workout.Workout
import com.patrykandpatrick.liftapp.testing.TestPreferenceRepository
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest

class GetLoadAdviceUseCaseTest {

    @Test
    fun `An exercise with history gets a suggestion`() = runTest {
        val advice = useCase(history = twoSessions()).invoke(workout())

        assertIs<LoadSuggestion>(advice[BENCH_ID]?.get(0))
    }

    @Test
    fun `One session of history says one more is needed`() = runTest {
        val advice = useCase(history = twoSessions().take(1)).invoke(workout())

        assertEquals(LoadAdvice.OneMoreSession, advice[BENCH_ID]?.get(0))
    }

    @Test
    fun `No history says nothing at all`() = runTest {
        val advice = useCase(history = emptyList()).invoke(workout())

        assertTrue(advice.isEmpty())
    }

    @Test
    fun `A finished workout gets no advice`() = runTest {
        val advice =
            useCase(history = twoSessions()).invoke(workout(endDate = WORKOUT_START.plusHours(1)))

        assertTrue(advice.isEmpty())
    }

    @Test
    fun `An exercise without a weight to set gets no advice`() = runTest {
        val advice =
            useCase(history = twoSessions()).invoke(workout(exerciseType = ExerciseType.Reps))

        assertTrue(advice.isEmpty())
    }

    @Test
    fun `The history asked for ends where this workout began`() = runTest {
        var askedBefore: LocalDateTime? = null
        val useCase =
            useCase(
                getRecentSessions = { _, before, _ ->
                    askedBefore = before
                    emptyList()
                }
            )

        useCase(workout())

        assertEquals(WORKOUT_START, askedBefore)
    }

    @Test
    fun `A workout in the plan's deload week is told to deload`() = runTest {
        // A two-cycle block of one-day cycles: the second day is the deload.
        val advice =
            useCase(history = twoSessions(), deloadEveryCycles = 2)
                .invoke(workout(start = PLAN_START.plusDays(1).atTime(18, 0)))

        val suggestion = assertIs<LoadSuggestion>(advice[BENCH_ID]?.get(0))
        assertIs<SuggestionReason.Deload>(suggestion.reason)
    }

    @Test
    fun `A day the plan adds sets to holds a load that would have gone up`() = runTest {
        // One-day cycles: the second day asks one set more than the first.
        val advice =
            useCase(history = twoSessions(), benchSetsByCycle = listOf(3, 4))
                .invoke(workout(start = PLAN_START.plusDays(1).atTime(18, 0), goal = topOfRange()))

        val suggestion = assertIs<LoadSuggestion>(advice[BENCH_ID]?.get(0))
        assertEquals(SuggestionReason.SetsAdded(1), suggestion.reason)
    }

    @Test
    fun `A day asking the same sets as the cycle before lets the load go up`() = runTest {
        val advice =
            useCase(history = twoSessions(), benchSetsByCycle = listOf(4, 4))
                .invoke(workout(start = PLAN_START.plusDays(1).atTime(18, 0), goal = topOfRange()))

        val suggestion = assertIs<LoadSuggestion>(advice[BENCH_ID]?.get(0))
        assertIs<SuggestionReason.LoadUp>(suggestion.reason)
    }

    @Test
    fun `A past session in a deload week is read past`() = runTest {
        val deloadDay = PLAN_START.plusDays(1).atTime(18, 0)
        val history = listOf(group(load = 90.0, reps = 8, date = deloadDay)) + twoSessions()

        val advice =
            useCase(history = history, deloadEveryCycles = 2)
                .invoke(workout(start = PLAN_START.plusDays(2).atTime(18, 0)))

        val suggestion = assertIs<LoadSuggestion>(advice[BENCH_ID]?.get(0))
        assertTrue(suggestion.load >= 100.0, "Progressed from the deload's 90 kg instead.")
    }

    @Test
    fun `Only the first set gets the loop's advice, and the rest carry its weight`() = runTest {
        val advice = useCase(history = twoSessions()).invoke(workout())

        assertEquals(setOf(0), advice[BENCH_ID]?.keys)
    }

    @Test
    fun `A set given a percentage of one-rep max gets its own load`() = runTest {
        val goal =
            Workout.Goal.default.copy(
                setTargets =
                    listOf(
                        SetTarget(minReps = 5, maxReps = 5, rir = 2, loadPercent = 70.0),
                        SetTarget(minReps = 5, maxReps = 5, rir = 2, loadPercent = 80.0),
                    )
            )

        val advice = useCase(history = twoSessions()).invoke(workout(goal = goal))

        val first = assertIs<LoadSuggestion>(advice[BENCH_ID]?.get(0))
        val second = assertIs<LoadSuggestion>(advice[BENCH_ID]?.get(1))
        assertIs<SuggestionReason.PercentOfOneRepMax>(first.reason)
        assertTrue(second.load > first.load, "80% should ask for more than 70%.")
    }

    @Test
    fun `A percentage with no history to estimate from says one more session is needed`() =
        runTest {
            val goal =
                Workout.Goal.default.copy(
                    setTargets = listOf(SetTarget(minReps = 5, maxReps = 5, loadPercent = 75.0))
                )

            val advice = useCase(history = emptyList()).invoke(workout(goal = goal))

            assertEquals(LoadAdvice.OneMoreSession, advice[BENCH_ID]?.get(0))
        }

    @Test
    fun `A stall answered by cutting volume names the costliest lift sharing the muscle`() =
        runTest {
            val others =
                listOf(
                    other(id = 20L, name = "Cable fly", cost = FatigueCost.Low),
                    other(id = 21L, name = "Dips", cost = FatigueCost.Moderate),
                    other(
                        id = 22L,
                        name = "Squat",
                        cost = FatigueCost.High,
                        muscle = Muscle.Quadriceps,
                    ),
                )

            val advice = useCase(history = fourFlatSessions()).invoke(workout(others = others))

            val suggestion = assertIs<LoadSuggestion>(advice[BENCH_ID]?.get(0))
            val reason = assertIs<SuggestionReason.Stalled>(suggestion.reason)
            assertEquals(StallEscalation.ReduceVolumeElsewhere, reason.step)
            assertEquals(VolumeCut(Name.Raw("Dips"), Muscle.Chest), reason.cut)
        }

    @Test
    fun `A cut names the muscle the two lifts share, not the stalled lift's first`() = runTest {
        val frenchPress =
            other(id = 20L, name = "French press", cost = FatigueCost.High, muscle = Muscle.Triceps)

        val advice =
            useCase(history = fourFlatSessions())
                .invoke(
                    workout(
                        mainMuscles = listOf(Muscle.Chest, Muscle.Triceps),
                        others = listOf(frenchPress),
                    )
                )

        val suggestion = assertIs<LoadSuggestion>(advice[BENCH_ID]?.get(0))
        val reason = assertIs<SuggestionReason.Stalled>(suggestion.reason)
        assertEquals(VolumeCut(Name.Raw("French press"), Muscle.Triceps), reason.cut)
    }

    private fun other(id: Long, name: String, cost: FatigueCost, muscle: Muscle = Muscle.Chest) =
        Workout.Exercise(
            id = id,
            name = Name.Raw(name),
            exerciseType = ExerciseType.Weight,
            mainMuscles = listOf(muscle),
            secondaryMuscles = emptyList(),
            tertiaryMuscles = emptyList(),
            goal = Workout.Goal.default,
            sets = emptyList(),
            fatigueCost = cost,
        )

    private suspend fun useCase(
        history: List<ExerciseSetGroup> = emptyList(),
        deloadEveryCycles: Int? = null,
        benchSetsByCycle: List<Int> = emptyList(),
        getRecentSessions: GetRecentSessionsContract = GetRecentSessionsContract { _, _, _ ->
            history
        },
    ): GetLoadAdviceUseCase {
        val preferences = TestPreferenceRepository()
        preferences.activePlan.set(
            ActivePlan(
                planID = 1L,
                startDate = PLAN_START,
                cycleCount = 10,
                deloadEveryCycles = deloadEveryCycles,
            )
        )
        return GetLoadAdviceUseCase(
            suggestLoad = SuggestLoadUseCase(),
            getRecentSessions = getRecentSessions,
            getActivePlan =
                GetActivePlanUseCase(
                    getPlanUseCase =
                        GetPlanUseCase {
                            flowOf(
                                Plan(
                                    id = 1L,
                                    name = null,
                                    description = "",
                                    items = listOf(Plan.Item.Rest),
                                )
                            )
                        },
                    activePlan = preferences.activePlan,
                ),
            getExerciseTargets = { planID, cycleIndex, itemOrderIndex ->
                flowOf(
                    listOfNotNull(
                        benchSetsByCycle.getOrNull(cycleIndex)?.let { sets ->
                            ExerciseTarget(
                                planID = planID,
                                cycleIndex = cycleIndex,
                                planItemOrderIndex = itemOrderIndex,
                                exerciseID = BENCH_ID,
                                sets = List(sets) { SetTarget(minReps = 8, maxReps = 9, rir = 2) },
                                restTime = 2.minutes,
                            )
                        }
                    )
                )
            },
            preferenceRepository = preferences,
        )
    }

    private fun workout(
        start: LocalDateTime = WORKOUT_START,
        endDate: LocalDateTime? = null,
        exerciseType: ExerciseType = ExerciseType.Weight,
        goal: Workout.Goal = Workout.Goal.default,
        mainMuscles: List<Muscle> = listOf(Muscle.Chest),
        others: List<Workout.Exercise> = emptyList(),
    ) =
        Workout(
            id = 1L,
            routineID = 1L,
            name = "Push",
            startDate = start,
            endDate = endDate,
            notes = "",
            exercises =
                listOf(
                    Workout.Exercise(
                        id = BENCH_ID,
                        name = Name.Raw("Bench press"),
                        exerciseType = exerciseType,
                        mainMuscles = mainMuscles,
                        secondaryMuscles = emptyList(),
                        tertiaryMuscles = emptyList(),
                        goal = goal,
                        sets = emptyList(),
                        loadIncrement = 2.5,
                    )
                ) + others,
        )

    /** A range the last session's nine reps top out, so the loop would add load. */
    private fun topOfRange() =
        Workout.Goal.default.copy(setTargets = listOf(SetTarget(minReps = 8, maxReps = 9, rir = 2)))

    /** Four sessions standing still: questioned, deloaded, and now volume elsewhere. */
    private fun fourFlatSessions() =
        (1L..4L).map { week ->
            group(load = 100.0, reps = 9, date = PLAN_START.minusWeeks(week).atTime(18, 0))
        }

    private fun twoSessions() =
        listOf(
            group(load = 100.0, reps = 9, date = PLAN_START.minusDays(7).atTime(18, 0)),
            group(load = 100.0, reps = 8, date = PLAN_START.minusDays(14).atTime(18, 0)),
        )

    private fun group(load: Double, reps: Int, date: LocalDateTime) =
        ExerciseSetGroup(
            workoutID = date.dayOfYear.toLong(),
            workoutName = "Push",
            exerciseID = BENCH_ID,
            sets =
                listOf(
                    ExerciseSet.Weight(
                        weight = load,
                        reps = reps,
                        weightUnit = MassUnit.Kilograms,
                        rir = 2,
                    )
                ),
            workoutStartDate = date,
        )

    private companion object {
        const val BENCH_ID = 3L
        val PLAN_START: LocalDate = LocalDate.of(2026, 9, 1)
        val WORKOUT_START: LocalDateTime = PLAN_START.atTime(18, 0)
    }
}
