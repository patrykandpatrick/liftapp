package com.patrykandpatrick.liftapp.domain.routine

import com.patrykandpatrick.liftapp.domain.exercise.ExerciseRole
import com.patrykandpatrick.liftapp.domain.exercise.ExerciseType
import com.patrykandpatrick.liftapp.domain.exercise.FatigueCost
import com.patrykandpatrick.liftapp.domain.muscle.Muscle
import com.patrykandpatrick.liftapp.domain.muscle.MuscleContainer
import java.io.Serializable

/** [fatigueCost] is already resolved against the role, so a reader never repeats that rule. */
data class RoutineExerciseItem(
    val id: Long,
    val name: String,
    val muscles: String,
    val type: ExerciseType,
    /** Null where nobody has classified the exercise; every reader has to answer for that. */
    val role: ExerciseRole? = null,
    val fatigueCost: FatigueCost = FatigueCost.of(null, role),
    override val primaryMuscles: List<Muscle> = emptyList(),
    override val secondaryMuscles: List<Muscle> = emptyList(),
    override val tertiaryMuscles: List<Muscle> = emptyList(),
) : Serializable, MuscleContainer {

    companion object {
        private const val serialVersionUID = 2L
    }
}
