package com.patrykandpatrick.liftapp.feature.plan.configurator.ui

import androidx.compose.runtime.Stable
import com.patrykandpatrick.liftapp.core.text.IntTextFieldState
import com.patrykandpatrick.liftapp.core.text.LocalDateTextFieldState
import com.patrykandpatrick.liftapp.domain.plan.Plan
import com.patrykandpatrick.liftapp.domain.target.PlanVolumeCheck
import com.patrykandpatrick.liftapp.domain.target.TrainingIntent
import java.time.LocalDate

@Stable
data class ScreenState(
    val plan: Plan,
    val startDate: LocalDateTextFieldState,
    val cycleCount: IntTextFieldState,
    val intent: TrainingIntent,
    val startingRir: IntTextFieldState,
    val deloadEveryCycles: IntTextFieldState,
    val baseSetCount: IntTextFieldState,
    val setsAddedPerCycle: Int,
    /** What the plan would ask at its heaviest with these values, before anything is written. */
    val volumeCheck: PlanVolumeCheck,
    val rebuildTargets: Boolean,
    val endDate: LocalDate,
    val lengthWeeks: Int,
    val lengthRemainingDays: Int,
)
