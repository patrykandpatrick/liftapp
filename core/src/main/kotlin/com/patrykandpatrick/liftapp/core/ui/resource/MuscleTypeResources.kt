package com.patrykandpatrick.liftapp.core.ui.resource

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.patrykandpatrick.liftapp.core.model.MuscleModel
import com.patrykandpatrick.liftapp.ui.theme.colorScheme

val MuscleModel.Type.color: Color
    @Composable
    get() =
        when (this) {
            MuscleModel.Type.Primary -> colorScheme.green
            MuscleModel.Type.Secondary -> colorScheme.yellow
            MuscleModel.Type.Tertiary -> colorScheme.orange
        }

/**
 * [color] moved toward the text colour. The tier colours are too light for small text on a light
 * card, and orange too dark on a dark one.
 */
val MuscleModel.Type.labelColor: Color
    @Composable get() = tierLabelColor(color)

@Composable
fun tierLabelColor(tierColor: Color): Color =
    lerp(
        start = tierColor,
        stop = colorScheme.foreground,
        fraction = if (colorScheme.isDarkColorScheme) 0.2f else 0.45f,
    )
