package com.patrykandpatrick.liftapp.domain.muscle

import com.patrykandpatrick.liftapp.domain.exercise.ExerciseType
import com.patrykandpatrick.liftapp.domain.muscle.RoutineMuscleSets.Source
import com.patrykandpatrick.liftapp.domain.routine.RoutineExerciseItem
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class RoutineMuscleSetsTest {

    private val deadlift =
        exercise(
            id = 1,
            name = "Deadlift",
            primary = listOf(Muscle.LowerBack, Muscle.Glutes, Muscle.Hamstrings),
            secondary = listOf(Muscle.Quadriceps),
            tertiary = listOf(Muscle.Abs, Muscle.Forearms, Muscle.Lats, Muscle.Traps),
        )
    private val row =
        exercise(
            id = 2,
            name = "Barbell row",
            primary = listOf(Muscle.Lats),
            secondary = listOf(Muscle.Traps, Muscle.RearDelts, Muscle.Biceps),
            tertiary = listOf(Muscle.Forearms),
        )
    private val curl =
        exercise(
            id = 3,
            name = "Barbell biceps curl",
            primary = listOf(Muscle.Biceps),
            secondary = listOf(Muscle.Forearms),
            tertiary = listOf(Muscle.FrontDelts),
        )

    @Test
    fun `Each set credits a primary muscle whole and a secondary half`() {
        val sets = RoutineMuscleSets.of(listOf(deadlift, row, curl), setCount = 3)

        val biceps = sets.worked.single { it.muscle == Muscle.Biceps }
        assertEquals(4.5, biceps.sets)
        assertEquals(
            listOf(
                Source("Barbell row", MuscleTier.Secondary, 3),
                Source("Barbell biceps curl", MuscleTier.Primary, 3),
            ),
            biceps.sources,
        )
    }

    @Test
    fun `The totals match what MuscleVolume credits`() {
        val exercises = listOf(deadlift, row, curl)
        val sets = RoutineMuscleSets.of(exercises, setCount = 3)
        val volume =
            exercises.fold(MuscleVolume.Empty) { volume, exercise ->
                volume + MuscleVolume.of(sets = 3, muscles = exercise)
            }

        sets.worked.forEach { assertEquals(volume[it.muscle], it.sets, it.muscle.name) }
        assertEquals(volume.workedMuscles, sets.worked.map { it.muscle })
    }

    @Test
    fun `A muscle that only steadies the load is listed apart, with where it does`() {
        val sets = RoutineMuscleSets.of(listOf(deadlift, row, curl), setCount = 3)

        assertEquals(listOf(Muscle.Abs, Muscle.FrontDelts), sets.steadied.map { it.muscle })
        assertEquals(
            listOf(Source("Deadlift", MuscleTier.Tertiary, 3)),
            sets.steadied.first().sources,
        )
    }

    @Test
    fun `Steadying sources follow the credited ones`() {
        val sets = RoutineMuscleSets.of(listOf(deadlift, row, curl), setCount = 3)

        val forearms = sets.worked.single { it.muscle == Muscle.Forearms }
        assertEquals(
            listOf(MuscleTier.Secondary, MuscleTier.Tertiary, MuscleTier.Tertiary),
            forearms.sources.map(Source::tier),
        )
    }

    @Test
    fun `An exercise listed twice is counted once`() {
        val sets = RoutineMuscleSets.of(listOf(curl, curl), setCount = 3)

        assertEquals(3.0, sets.worked.single { it.muscle == Muscle.Biceps }.sets)
    }

    @Test
    fun `Cardio credits nothing and lists nothing`() {
        val run =
            exercise(
                id = 4,
                name = "Run",
                primary = listOf(Muscle.Quadriceps),
                type = ExerciseType.Cardio,
            )

        val sets = RoutineMuscleSets.of(listOf(run), setCount = 3)

        assertTrue(sets.worked.isEmpty())
        assertTrue(sets.steadied.isEmpty())
        assertEquals(0.0, sets.maxSets)
    }

    @Test
    fun `A muscle named in two tiers of one exercise takes the higher`() {
        val sets =
            RoutineMuscleSets.of(
                listOf(
                    exercise(
                        id = 5,
                        name = "Odd",
                        primary = listOf(Muscle.Chest),
                        secondary = listOf(Muscle.Chest),
                        tertiary = listOf(Muscle.Chest),
                    )
                ),
                setCount = 2,
            )

        assertEquals(listOf(Source("Odd", MuscleTier.Primary, 2)), sets.worked.single().sources)
    }

    private fun exercise(
        id: Long,
        name: String,
        primary: List<Muscle> = emptyList(),
        secondary: List<Muscle> = emptyList(),
        tertiary: List<Muscle> = emptyList(),
        type: ExerciseType = ExerciseType.Weight,
    ) =
        RoutineExerciseItem(
            id = id,
            name = name,
            muscles = "",
            type = type,
            primaryMuscles = primary,
            secondaryMuscles = secondary,
            tertiaryMuscles = tertiary,
        )
}
