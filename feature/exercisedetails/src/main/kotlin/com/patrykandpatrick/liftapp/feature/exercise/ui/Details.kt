package com.patrykandpatrick.liftapp.feature.exercise.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.patrykandpatrick.liftapp.core.model.Unfold
import com.patrykandpatrick.liftapp.core.ui.image.MuscleImage
import com.patrykandpatrick.liftapp.core.ui.image.muscleTiersSection
import com.patrykandpatrick.liftapp.domain.model.Loadable
import com.patrykandpatrick.liftapp.feature.exercise.model.ScreenState
import com.patrykandpatrick.liftapp.ui.dimens.LocalDimens

@Composable
internal fun Details(modifier: Modifier = Modifier) {
    val viewModel: ExerciseDetailsViewModel = hiltViewModel()

    val state by viewModel.screenState.collectAsState()

    Details(modifier = modifier, loadableScreenState = state)
}

@Composable
private fun Details(modifier: Modifier = Modifier, loadableScreenState: Loadable<ScreenState>) {
    val dimens = LocalDimens.current

    loadableScreenState.Unfold { state ->
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = dimens.screen.padding),
        ) {
            item(key = "image") {
                MuscleImage(
                    model = state,
                    modifier = Modifier.padding(horizontal = dimens.screen.padding),
                )
            }
            muscleTiersSection(muscles = state.muscles)
        }
    }
}
