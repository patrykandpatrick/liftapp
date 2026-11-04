package com.patrykandpatrick.liftapp.feature.newexercise.model

import com.patrykandpatrick.liftapp.domain.exercise.ExerciseRole
import com.patrykandpatrick.liftapp.domain.exercise.ExerciseType
import com.patrykandpatrick.liftapp.domain.exercise.FatigueCost
import com.patrykandpatrick.liftapp.domain.exercise.ProgressionPolicy
import com.patrykandpatrick.liftapp.domain.muscle.Muscle

sealed interface Action {
    data class UpdateName(val name: String) : Action

    data class UpdateExerciseType(val exerciseType: ExerciseType) : Action

    data class UpdateRole(val role: ExerciseRole?) : Action

    data class UpdateProgressionPolicy(val progressionPolicy: ProgressionPolicy) : Action

    /** Null follows the role. */
    data class UpdateFatigueCost(val fatigueCost: FatigueCost?) : Action

    data class MainMuscleListAction(val listAction: ListAction) : Action

    data class SecondaryMuscleListAction(val listAction: ListAction) : Action

    data class TertiaryMuscleListAction(val listAction: ListAction) : Action

    data object Save : Action

    data object PopBackStack : Action

    sealed interface ListAction {
        data class ToggleMuscle(val muscle: Muscle) : ListAction

        data object Clear : ListAction
    }
}
