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
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import org.junit.Test

class TargetGeneratorTest {

    private val generator = TargetGenerator()

    @Test
    fun `A target is written for every cycle, day and exercise`() {
        val targets = generator(twoDayPlan(), parameters(cycleCount = 3))

        // Four exercises on the training day, none on the rest day, times three cycles.
        assertEquals(12, targets.size)
        assertEquals(setOf(0, 1, 2), targets.map { it.cycleIndex }.toSet())
        assertEquals(setOf(0), targets.map { it.planItemOrderIndex }.toSet())
    }

    @Test
    fun `Asking for some cycles writes those exactly as a full run would`() {
        val parameters = parameters(cycleCount = 5, startingRir = 3)

        val some = generator(twoDayPlan(), parameters, cycles = listOf(1, 4))

        assertEquals(
            generator(twoDayPlan(), parameters).filter { it.cycleIndex in setOf(1, 4) },
            some,
        )
    }

    @Test
    fun `Rest days get nothing, because there is nothing to prescribe`() {
        val targets = generator(twoDayPlan(), parameters(cycleCount = 1))

        assertTrue(targets.none { it.planItemOrderIndex == REST_DAY_INDEX })
    }

    @Test
    fun `Intent picks the rep range, so a strength block is not prescribed a growth block's reps`() {
        val strength = generator(twoDayPlan(), parameters(intent = TrainingIntent.Strength))
        val hypertrophy = generator(twoDayPlan(), parameters(intent = TrainingIntent.Hypertrophy))

        assertEquals(3..5, strength.forExercise(BENCH_ID).sets.first().repRange)
        assertEquals(6..10, hypertrophy.forExercise(BENCH_ID).sets.first().repRange)
    }

    @Test
    fun `Role picks the rep range within one intent`() {
        val targets = generator(twoDayPlan(), parameters(intent = TrainingIntent.Hypertrophy))

        assertEquals(6..10, targets.forExercise(BENCH_ID).sets.first().repRange)
        assertEquals(10..15, targets.forExercise(CURL_ID).sets.first().repRange)
    }

    @Test
    fun `RIR ramps down across the cycles rather than bottoming out at once`() {
        val targets = generator(twoDayPlan(), parameters(cycleCount = 4, startingRir = 3))

        val rirByCycle = (0..3).map { targets.forExercise(BENCH_ID, cycle = it).sets.first().rir }

        assertEquals(listOf(3, 2, 2, 1), rirByCycle)
    }

    @Test
    fun `The ramp finishes at the floor of the role's band, never below it`() {
        val targets = generator(twoDayPlan(), parameters(cycleCount = 5, startingRir = 4))

        val last = targets.forExercise(BENCH_ID, cycle = 4).sets.first()

        assertEquals(1, last.rir, "A primary compound's band bottoms out at 1 RIR.")
    }

    @Test
    fun `A start already at the floor stays there instead of being ramped up to fall from`() {
        val targets = generator(twoDayPlan(), parameters(cycleCount = 4, startingRir = 0))

        val rirByCycle = (0..3).map { targets.forExercise(BENCH_ID, cycle = it).sets.first().rir }

        assertEquals(listOf(0, 0, 0, 0), rirByCycle)
    }

    @Test
    fun `By default the set count holds, and progress is left to the load`() {
        val targets = generator(twoDayPlan(), parameters(cycleCount = 4, baseSetCount = 3))

        val setsByCycle = (0..3).map { targets.forExercise(BENCH_ID, cycle = it).setCount }

        assertEquals(listOf(3, 3, 3, 3), setsByCycle)
    }

    @Test
    fun `Set count climbs by the sets added each cycle, up to two over the start`() {
        val targets =
            generator(
                twoDayPlan(),
                parameters(cycleCount = 5, baseSetCount = 3, setsAddedPerCycle = 1),
            )

        val setsByCycle = (0..4).map { targets.forExercise(BENCH_ID, cycle = it).setCount }

        assertEquals(listOf(3, 4, 5, 5, 5), setsByCycle)
    }

    @Test
    fun `A steep ramp reaches the cap at once rather than passing it`() {
        val targets =
            generator(
                twoDayPlan(),
                parameters(cycleCount = 4, baseSetCount = 3, setsAddedPerCycle = 3),
            )

        val setsByCycle = (0..3).map { targets.forExercise(BENCH_ID, cycle = it).setCount }

        assertEquals(listOf(3, 5, 5, 5), setsByCycle)
    }

    @Test
    fun `Added sets are shared out within a session's limit for a muscle`() {
        val plan = twoDayPlan(exercises = listOf(chestPress(1L), chestPress(2L)))

        val targets =
            generator(plan, parameters(cycleCount = 3, baseSetCount = 3, setsAddedPerCycle = 1))

        // Six chest sets to start; the first cycle's two additions make eight, and nothing passes
        // it.
        val firstSets = (0..2).map { targets.forExercise(1L, cycle = it).setCount }
        val secondSets = (0..2).map { targets.forExercise(2L, cycle = it).setCount }
        assertEquals(listOf(3, 4, 4), firstSets)
        assertEquals(listOf(3, 4, 4), secondSets)
    }

    @Test
    fun `The session limit withholds added sets but never removes the starting ones`() {
        val plan = twoDayPlan(exercises = listOf(chestPress(1L), chestPress(2L), chestPress(3L)))

        val targets =
            generator(plan, parameters(cycleCount = 3, baseSetCount = 3, setsAddedPerCycle = 1))

        assertTrue(targets.all { it.setCount == 3 }, "Nine chest sets to start, already past 8.")
    }

    @Test
    fun `A muscle only assisting counts toward the session's limit at half a set`() {
        val assisting =
            chestPress(2L).copy(primaryMuscles = listOf(Muscle.Triceps), secondaryMuscles = chest)
        val plan = twoDayPlan(exercises = listOf(chestPress(1L), assisting))

        val targets =
            generator(plan, parameters(cycleCount = 3, baseSetCount = 4, setsAddedPerCycle = 1))

        // Four chest sets and four halves make six. A round adds one press set and half a set from
        // the assisting lift's own, reaching seven and a half, so a second press set would pass 8.
        assertEquals(5, targets.forExercise(1L, cycle = 2).setCount)
    }

    @Test
    fun `Adding no sets holds the count for the whole block`() {
        val targets =
            generator(
                twoDayPlan(),
                parameters(cycleCount = 4, baseSetCount = 4, setsAddedPerCycle = 0),
            )

        val setsByCycle = (0..3).map { targets.forExercise(BENCH_ID, cycle = it).setCount }

        assertEquals(listOf(4, 4, 4, 4), setsByCycle)
    }

    @Test
    fun `A high-cost lift grows at half the rate, and reaches the same cap later`() {
        val targets =
            generator(
                twoDayPlan(exercises = listOf(bench(), deadlift())),
                parameters(cycleCount = 6, setsAddedPerCycle = 1),
            )

        val deadliftSets = (0..5).map { targets.forExercise(DEADLIFT_ID, cycle = it).setCount }
        val benchSets = (0..5).map { targets.forExercise(BENCH_ID, cycle = it).setCount }

        assertEquals(listOf(3, 3, 4, 4, 5, 5), deadliftSets)
        assertEquals(listOf(3, 4, 5, 5, 5, 5), benchSets)
    }

    @Test
    fun `A high-cost lift is never prescribed more than ten reps`() {
        val targets =
            generator(
                twoDayPlan(exercises = listOf(highCostIsolation())),
                parameters(intent = TrainingIntent.Hypertrophy),
            )

        assertTrue(targets.forExercise(HIGH_COST_ID).sets.all { it.maxReps <= 10 })
    }

    @Test
    fun `A single-cycle plan ramps nothing, because there is nowhere to ramp to`() {
        val targets = generator(twoDayPlan(), parameters(cycleCount = 1, startingRir = 3))

        val only = targets.forExercise(BENCH_ID)

        assertEquals(3, only.setCount)
        assertEquals(2, only.sets.first().rir, "Clamped to the band the role allows.")
    }

    @Test
    fun `Rest time comes from the role, not from the intent`() {
        val targets = generator(twoDayPlan(), parameters(intent = TrainingIntent.Hypertrophy))

        assertEquals(2.minutes, targets.forExercise(BENCH_ID).restTime)
        assertEquals(90L, targets.forExercise(CURL_ID).restTime.inWholeSeconds)
    }

    @Test
    fun `Cardio is never given reps in reserve, which would mean nothing for a run`() {
        val targets = generator(twoDayPlan(), parameters())

        targets.forExercise(RUN_ID).sets.forEach { assertNull(it.rir) }
    }

    @Test
    fun `An unclassified exercise still gets a target rather than being skipped`() {
        val targets = generator(twoDayPlan(), parameters(intent = TrainingIntent.Strength))

        assertEquals(8..12, targets.forExercise(UNCLASSIFIED_ID).sets.first().repRange)
    }

    @Test
    fun `Load is left unprescribed, because nothing here knows the lifter's numbers`() {
        val targets = generator(twoDayPlan(), parameters())

        assertTrue(targets.all { target -> target.sets.all { it.loadPercent == null } })
    }

    @Test
    fun `An exercise listed twice in a routine is prescribed once`() {
        val plan = twoDayPlan(exercises = listOf(bench(), bench()))

        val targets = generator(plan, parameters(cycleCount = 1))

        assertEquals(1, targets.size)
    }

    private val SetTarget.repRange: IntRange
        get() = minReps..maxReps

    private fun List<ExerciseTarget>.forExercise(id: Long, cycle: Int = 0): ExerciseTarget =
        single {
            it.exerciseID == id && it.cycleIndex == cycle
        }

    private fun parameters(
        intent: TrainingIntent = TrainingIntent.Both,
        cycleCount: Int = 1,
        startingRir: Int = GenerationParameters.DEFAULT_STARTING_RIR,
        baseSetCount: Int = TargetDefaults.SET_COUNT,
        mesocycle: Mesocycle = Mesocycle.Continuous,
        setsAddedPerCycle: Int = GenerationParameters.DEFAULT_SETS_ADDED_PER_CYCLE,
    ) =
        GenerationParameters(
            intent = intent,
            cycleCount = cycleCount,
            startingRir = startingRir,
            baseSetCount = baseSetCount,
            mesocycle = mesocycle,
            setsAddedPerCycle = setsAddedPerCycle,
        )

    // Moderate, as the seeded bench press is: a primary compound, but not a heavy hinge.
    private fun bench() =
        RoutineExerciseItem(
            BENCH_ID,
            "Bench Press",
            "Chest",
            ExerciseType.Weight,
            ExerciseRole.PrimaryCompound,
            fatigueCost = FatigueCost.Moderate,
        )

    private fun deadlift() =
        RoutineExerciseItem(
            DEADLIFT_ID,
            "Deadlift",
            "Back",
            ExerciseType.Weight,
            ExerciseRole.PrimaryCompound,
        )

    private fun highCostIsolation() =
        RoutineExerciseItem(
            HIGH_COST_ID,
            "Heavy thing",
            "Back",
            ExerciseType.Weight,
            ExerciseRole.Isolation,
            fatigueCost = FatigueCost.High,
        )

    private fun twoDayPlan(
        exercises: List<RoutineExerciseItem> = listOf(bench(), curl(), run(), unclassified())
    ): Plan =
        Plan(
            id = PLAN_ID,
            name = "Upper/Lower",
            description = "",
            items =
                listOf(
                    Plan.Item.Routine(
                        RoutineWithExercises(
                            id = 1L,
                            name = "Push",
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
                    ),
                    Plan.Item.Rest,
                ),
        )

    private fun chestPress(id: Long) =
        RoutineExerciseItem(
            id,
            "Press $id",
            "Chest",
            ExerciseType.Weight,
            ExerciseRole.SecondaryCompound,
            primaryMuscles = chest,
        )

    private val chest = listOf(Muscle.Chest)

    private fun curl() =
        RoutineExerciseItem(CURL_ID, "Curl", "Biceps", ExerciseType.Weight, ExerciseRole.Isolation)

    private fun run() =
        RoutineExerciseItem(RUN_ID, "Long run", "Legs", ExerciseType.Cardio, role = null)

    private fun unclassified() =
        RoutineExerciseItem(UNCLASSIFIED_ID, "My lift", "Chest", ExerciseType.Weight, role = null)

    private companion object {
        const val PLAN_ID = 1L
        const val BENCH_ID = 6L
        const val CURL_ID = 4L
        const val RUN_ID = 12L
        const val UNCLASSIFIED_ID = 99L
        const val DEADLIFT_ID = 8L
        const val HIGH_COST_ID = 100L
        const val REST_DAY_INDEX = 1
    }

    @Test
    fun `The last cycle of a block is a deload, and only that one`() {
        val targets =
            generator(
                twoDayPlan(),
                parameters(cycleCount = 6, mesocycle = Mesocycle(3), setsAddedPerCycle = 1),
            )

        val setsByCycle = (0..5).map { targets.forExercise(BENCH_ID, cycle = it).setCount }

        // Two accumulating weeks then a deload at half the second, rounded up, twice over.
        assertEquals(listOf(3, 4, 2, 3, 4, 2), setsByCycle)
    }

    @Test
    fun `A deload raises effort well clear of failure`() {
        val targets = generator(twoDayPlan(), parameters(cycleCount = 3, mesocycle = Mesocycle(3)))

        val deload = targets.forExercise(BENCH_ID, cycle = 2).sets.first()

        assertEquals(4, deload.rir, "A primary compound's floor is 1 RIR, raised by three.")
    }

    @Test
    fun `A deload cuts sets but never to none`() {
        val targets =
            generator(
                twoDayPlan(),
                parameters(cycleCount = 2, mesocycle = Mesocycle(2), baseSetCount = 1),
            )

        assertEquals(1, targets.forExercise(BENCH_ID, cycle = 1).setCount)
    }

    @Test
    fun `Each block starts its ramps over rather than running straight through`() {
        val targets =
            generator(
                twoDayPlan(),
                parameters(cycleCount = 6, mesocycle = Mesocycle(3), startingRir = 3),
            )

        val rirByCycle = (0..5).map { targets.forExercise(BENCH_ID, cycle = it).sets.first().rir }

        // Two accumulating weeks per block: 3 then 1, deload at 4, then the same again.
        assertEquals(listOf(3, 1, 4, 3, 1, 4), rirByCycle)
    }

    @Test
    fun `A plan with no deloads is one block, its ramp capped however long it runs`() {
        val targets = generator(twoDayPlan(), parameters(cycleCount = 12, setsAddedPerCycle = 1))

        assertEquals(5, targets.forExercise(BENCH_ID, cycle = 11).setCount)
    }

    @Test
    fun `A deload halves the capped count`() {
        val targets =
            generator(
                twoDayPlan(),
                parameters(cycleCount = 5, mesocycle = Mesocycle(5), setsAddedPerCycle = 3),
            )

        val setsByCycle = (0..4).map { targets.forExercise(BENCH_ID, cycle = it).setCount }

        assertEquals(listOf(3, 5, 5, 5, 3), setsByCycle)
    }
}
