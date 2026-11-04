package com.patrykandpatrick.liftapp.core.ui.resource

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.patrykandpatrick.liftapp.core.R
import com.patrykandpatrick.liftapp.domain.exercise.FatigueCost

val FatigueCost.nameRes: Int
    @StringRes
    get() =
        when (this) {
            FatigueCost.Low -> R.string.fatigue_cost_low
            FatigueCost.Moderate -> R.string.fatigue_cost_moderate
            FatigueCost.High -> R.string.fatigue_cost_high
        }

val FatigueCost.prettyName: String
    @Composable get() = stringResource(id = nameRes)
