package com.patrykandpatrick.liftapp.feature.newexercise.model

import android.os.Parcelable
import androidx.compose.runtime.Immutable
import com.patrykandpatrick.liftapp.domain.Constants.Database.ID_NOT_SET
import com.patrykandpatrick.liftapp.domain.exercise.ExerciseRole
import com.patrykandpatrick.liftapp.domain.exercise.ExerciseType
import com.patrykandpatrick.liftapp.domain.exercise.FatigueCost
import com.patrykandpatrick.liftapp.domain.exercise.ProgressionPolicy
import com.patrykandpatrick.liftapp.domain.model.Name
import com.patrykandpatrick.liftapp.domain.muscle.Muscle
import com.patrykandpatrick.liftapp.domain.validation.Validatable
import com.patrykandpatrick.liftapp.domain.validation.toInvalid
import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parcelize

sealed class NewExerciseState {

    abstract val id: Long
    abstract val name: Validatable<Name>
    abstract val displayName: String
    abstract val type: ExerciseType
    abstract val primaryMuscles: Validatable<List<Muscle>>
    abstract val secondaryMuscles: List<Muscle>
    abstract val tertiaryMuscles: List<Muscle>
    abstract val role: ExerciseRole?
    abstract val progressionPolicy: ProgressionPolicy

    /** Null follows the [role]. */
    abstract val fatigueCost: FatigueCost?

    abstract val showErrors: Boolean

    val disabledMainMuscles by lazy { secondaryMuscles + tertiaryMuscles }

    val disabledSecondaryMuscles by lazy { primaryMuscles.value + tertiaryMuscles }

    val disabledTertiaryMuscles by lazy { primaryMuscles.value + secondaryMuscles }

    val showNameError: Boolean
        get() = showErrors && name.isInvalid

    val showMainMusclesError: Boolean
        get() = showErrors && primaryMuscles.isInvalid

    fun copyState(
        name: Validatable<Name> = this.name,
        displayName: String = this.displayName,
        type: ExerciseType = this.type,
        mainMuscles: Validatable<List<Muscle>> = this.primaryMuscles,
        secondaryMuscles: List<Muscle> = this.secondaryMuscles,
        tertiaryMuscles: List<Muscle> = this.tertiaryMuscles,
        role: ExerciseRole? = this.role,
        progressionPolicy: ProgressionPolicy = this.progressionPolicy,
        fatigueCost: FatigueCost? = this.fatigueCost,
    ): NewExerciseState =
        when {
            name is Validatable.Valid && mainMuscles is Validatable.Valid ->
                Valid(
                    name = name,
                    displayName = displayName,
                    type = type,
                    primaryMuscles = mainMuscles,
                    secondaryMuscles = secondaryMuscles,
                    tertiaryMuscles = tertiaryMuscles,
                    role = role,
                    progressionPolicy = progressionPolicy,
                    fatigueCost = fatigueCost,
                    id = id,
                )
            else ->
                Invalid(
                    name = name,
                    displayName = displayName,
                    type = type,
                    primaryMuscles = mainMuscles,
                    secondaryMuscles = secondaryMuscles,
                    tertiaryMuscles = tertiaryMuscles,
                    role = role,
                    progressionPolicy = progressionPolicy,
                    fatigueCost = fatigueCost,
                    showErrors = showErrors && (name.isValid.not() || mainMuscles.isValid.not()),
                    id = id,
                )
        }

    @Parcelize
    @Immutable
    data class Valid(
        override val name: Validatable.Valid<Name>,
        override val displayName: String,
        override val type: ExerciseType,
        override val primaryMuscles: Validatable.Valid<List<Muscle>>,
        override val secondaryMuscles: List<Muscle>,
        override val tertiaryMuscles: List<Muscle>,
        override val role: ExerciseRole? = null,
        override val progressionPolicy: ProgressionPolicy = ProgressionPolicy.DoubleProgression,
        override val fatigueCost: FatigueCost? = null,
        override val id: Long = ID_NOT_SET,
    ) : NewExerciseState(), Parcelable {

        @IgnoredOnParcel override val showErrors: Boolean = false

        companion object {
            const val serialVersionUID = 1L
        }
    }

    @Parcelize
    @Immutable
    data class Invalid(
        override val name: Validatable<Name> = Name.Empty.toInvalid(),
        override val displayName: String = Name.Empty.value,
        override val type: ExerciseType = ExerciseType.Cardio,
        override val primaryMuscles: Validatable<List<Muscle>> = emptyList<Muscle>().toInvalid(),
        override val secondaryMuscles: List<Muscle> = emptyList(),
        override val tertiaryMuscles: List<Muscle> = emptyList(),
        override val role: ExerciseRole? = null,
        override val progressionPolicy: ProgressionPolicy = ProgressionPolicy.DoubleProgression,
        override val fatigueCost: FatigueCost? = null,
        override val showErrors: Boolean = false,
        override val id: Long = ID_NOT_SET,
    ) : NewExerciseState(), Parcelable {

        companion object {
            const val serialVersionUID = 1L
        }
    }
}
