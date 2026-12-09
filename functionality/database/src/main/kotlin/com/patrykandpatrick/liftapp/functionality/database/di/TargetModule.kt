package com.patrykandpatrick.liftapp.functionality.database.di

import com.patrykandpatrick.liftapp.domain.muscle.GetPlannedCycleVolumeContract
import com.patrykandpatrick.liftapp.domain.target.GetExerciseTargetsContract
import com.patrykandpatrick.liftapp.domain.target.GetPlanDayTargetsContract
import com.patrykandpatrick.liftapp.domain.target.GetPlanTargetsContract
import com.patrykandpatrick.liftapp.domain.target.TargetRepository
import com.patrykandpatrick.liftapp.domain.target.UpsertExerciseTargetsContract
import com.patrykandpatrick.liftapp.functionality.database.target.RoomTargetRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent

@Module
@InstallIn(ViewModelComponent::class)
interface TargetModule {
    @Binds fun bindTargetRepository(repository: RoomTargetRepository): TargetRepository

    @Binds
    fun bindGetExerciseTargetsContract(repository: RoomTargetRepository): GetExerciseTargetsContract

    @Binds
    fun bindGetPlannedCycleVolumeContract(
        repository: RoomTargetRepository
    ): GetPlannedCycleVolumeContract

    @Binds fun bindGetPlanTargetsContract(repository: RoomTargetRepository): GetPlanTargetsContract

    @Binds
    fun bindGetPlanDayTargetsContract(repository: RoomTargetRepository): GetPlanDayTargetsContract

    @Binds
    fun bindUpsertExerciseTargetsContract(
        repository: RoomTargetRepository
    ): UpsertExerciseTargetsContract
}
