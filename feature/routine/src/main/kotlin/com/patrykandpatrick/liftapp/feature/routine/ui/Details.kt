package com.patrykandpatrick.liftapp.feature.routine.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.patrykandpatrick.liftapp.core.model.Unfold
import com.patrykandpatrick.liftapp.core.ui.image.MuscleImage
import com.patrykandpatrick.liftapp.core.ui.image.muscleTiersSection
import com.patrykandpatrick.liftapp.domain.model.Loadable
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                top = dimens.screen.padding,
                bottom = dimens.screen.padding + bottomPadding,
            ),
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
