package com.patrykandpatrick.liftapp.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.liftapp.core.R
import com.patrykandpatrick.liftapp.core.extension.joinToPrettyString
import com.patrykandpatrick.liftapp.core.ui.resource.listContinuationStringRes
import com.patrykandpatrick.liftapp.domain.target.CheckPlanVolumeUseCase
import com.patrykandpatrick.liftapp.domain.target.MusclePeak
import com.patrykandpatrick.liftapp.domain.target.PlanVolumeCheck

/**
 * What a plan asks too much or too little of. Warns, never blocks. [addsSets] says the plan ramps
 * its sets, which makes adding fewer a way to bring the heaviest week down.
 */
@Composable
fun PlanVolumeWarnings(
    check: PlanVolumeCheck,
    modifier: Modifier = Modifier,
    addsSets: Boolean = false,
) {
    if (check.isEmpty) return

    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = modifier) {
        if (check.overloadedMuscles.isNotEmpty()) {
            InfoCard(
                text =
                    stringResource(
                        if (addsSets) {
                            R.string.training_plan_volume_warning_ramp
                        } else {
                            R.string.training_plan_volume_warning
                        },
                        check.overloadedMuscles.toPrettyString(),
                    )
            )
        }

        if (check.underTrainedMuscles.isNotEmpty()) {
            InfoCard(
                text =
                    stringResource(
                        R.string.training_plan_volume_low_warning,
                        check.underTrainedMuscles.toPrettyString(),
                    )
            )
        }

        check.heavyDays.forEach { day ->
            InfoCard(
                text =
                    stringResource(
                        R.string.training_plan_heavy_day_warning,
                        day.routineName,
                        day.highCostSets,
                        CheckPlanVolumeUseCase.HIGH_COST_SETS_PER_SESSION,
                    )
            )
        }
    }
}

@Composable
private fun List<MusclePeak>.toPrettyString(): String = joinToPrettyString { peak ->
    stringResource(
        R.string.training_plan_volume_warning_muscle,
        peak.weeklySets,
        pluralStringResource(R.plurals.set_count, peak.weeklySets),
        stringResource(peak.muscle.listContinuationStringRes),
    )
}
