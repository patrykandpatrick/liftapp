package com.patrykandpatrick.liftapp.domain.target

import kotlinx.coroutines.flow.Flow

fun interface GetPlanTargetsContract {
    /** Every target the plan holds, across all its cycles and days. */
    fun getPlanTargets(planID: Long): Flow<List<ExerciseTarget>>
}
