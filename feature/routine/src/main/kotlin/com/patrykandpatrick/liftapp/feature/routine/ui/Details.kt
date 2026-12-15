package com.patrykandpatrick.liftapp.feature.routine.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.liftapp.core.model.Unfold
import com.patrykandpatrick.liftapp.core.ui.image.ShadedMuscleImage
import com.patrykandpatrick.liftapp.domain.model.Loadable
import com.patrykandpatrick.liftapp.domain.muscle.Muscle
import com.patrykandpatrick.liftapp.feature.routine.model.ScreenState
import com.patrykandpatrick.liftapp.ui.dimens.LocalDimens

@Composable
internal fun Details(
    loadableState: Loadable<ScreenState>,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    loadableState.Unfold { state ->
        Details(state = state, bottomPadding = bottomPadding, modifier = modifier)
    }
}

@Composable
private fun Details(state: ScreenState, bottomPadding: Dp, modifier: Modifier = Modifier) {
    val dimens = LocalDimens.current
    var openMuscle by rememberSaveable { mutableStateOf<Muscle?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                top = dimens.screen.padding,
                bottom = dimens.screen.padding + bottomPadding,
            ),
    ) {
        item(key = "image") {
            Column(
                modifier = Modifier.padding(horizontal = dimens.screen.padding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShadedMuscleImage(shades = state.muscleShades)
                if (state.muscleSets.maxSets > 0) {
                    WorkingSetsLegend(maxSets = state.muscleSets.maxSets)
                }
            }
        }
        routineMusclesSection(
            muscleSets = state.muscleSets,
            onMuscleClick = { muscle -> openMuscle = muscle },
        )
    }

    val openSets = openMuscle?.let { muscle ->
        (state.muscleSets.worked + state.muscleSets.steadied).find { it.muscle == muscle }
    }
    if (openSets != null) {
        MuscleSetsSheet(
            sets = openSets,
            routineName = state.name,
            onDismissRequest = { openMuscle = null },
        )
    }
}
