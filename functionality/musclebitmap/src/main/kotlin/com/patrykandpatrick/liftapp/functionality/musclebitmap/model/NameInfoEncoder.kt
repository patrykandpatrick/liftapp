package com.patrykandpatrick.liftapp.functionality.musclebitmap.model

import com.patrykandpatrick.liftapp.domain.muscle.Muscle
import com.patrykandpatrick.liftapp.domain.muscle.MuscleShades

interface NameInfoEncoder {

    fun encodeToName(
        primaryMuscles: List<Muscle>,
        secondaryMuscles: List<Muscle>,
        tertiaryMuscles: List<Muscle>,
        isDark: Boolean,
    ): String

    fun encodeShadesToName(shades: MuscleShades, isDark: Boolean): String
}
