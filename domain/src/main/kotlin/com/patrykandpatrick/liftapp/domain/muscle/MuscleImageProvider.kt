package com.patrykandpatrick.liftapp.domain.muscle

interface MuscleImageProvider {

    suspend fun getMuscleImagePath(
        primaryMuscles: List<Muscle>,
        secondaryMuscles: List<Muscle>,
        tertiaryMuscles: List<Muscle>,
        isDark: Boolean,
    ): String

    suspend fun getMuscleImagePath(muscleContainer: MuscleContainer, isDark: Boolean): String =
        getMuscleImagePath(
            primaryMuscles = muscleContainer.primaryMuscles,
            secondaryMuscles = muscleContainer.secondaryMuscles,
            tertiaryMuscles = muscleContainer.tertiaryMuscles,
            isDark = isDark,
        )

    /**
     * A diagram with each muscle in [shades] filled in the primary colour, as strongly as its
     * level.
     */
    suspend fun getShadedMuscleImagePath(shades: MuscleShades, isDark: Boolean): String

    fun getShadedMuscleImageName(shades: MuscleShades, isDark: Boolean): String

    suspend fun invalidateMuscleImage(path: String)

    fun getMuscleImageName(
        primaryMuscles: List<Muscle>,
        secondaryMuscles: List<Muscle>,
        tertiaryMuscles: List<Muscle>,
        isDark: Boolean,
    ): String

    fun getMuscleImageName(muscleContainer: MuscleContainer, isDark: Boolean): String =
        getMuscleImageName(
            primaryMuscles = muscleContainer.primaryMuscles,
            secondaryMuscles = muscleContainer.secondaryMuscles,
            tertiaryMuscles = muscleContainer.tertiaryMuscles,
            isDark = isDark,
        )
}
