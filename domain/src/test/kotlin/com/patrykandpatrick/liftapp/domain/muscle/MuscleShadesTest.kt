package com.patrykandpatrick.liftapp.domain.muscle

import kotlin.test.assertEquals
import org.junit.Test

class MuscleShadesTest {

    @Test
    fun `The most worked muscle is full and the rest scale down from it`() {
        val shades =
            MuscleShades.of(
                mapOf(
                    Muscle.Lats to 7.0,
                    Muscle.Traps to 3.5,
                    Muscle.Glutes to 3.0,
                    Muscle.Forearms to 1.5,
                )
            )

        assertEquals(
            mapOf(Muscle.Lats to 4, Muscle.Traps to 2, Muscle.Glutes to 2, Muscle.Forearms to 1),
            shades.levels,
        )
    }

    @Test
    fun `A muscle with no sets is left unfilled`() {
        val shades = MuscleShades.of(mapOf(Muscle.Lats to 2.0, Muscle.Abs to 0.0))

        assertEquals(mapOf(Muscle.Lats to MuscleShades.LEVELS), shades.levels)
    }

    @Test
    fun `No sets at all shade nothing`() {
        assertEquals(MuscleShades.Empty, MuscleShades.of(mapOf(Muscle.Abs to 0.0)))
        assertEquals(MuscleShades.Empty, MuscleShades.of(emptyMap()))
    }
}
