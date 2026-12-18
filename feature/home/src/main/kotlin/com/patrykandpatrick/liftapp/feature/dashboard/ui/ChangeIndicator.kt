package com.patrykandpatrick.liftapp.feature.dashboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.liftapp.core.format.LocalFormatter
import com.patrykandpatrick.liftapp.domain.format.Formatter
import com.patrykandpatrick.liftapp.ui.component.LiftAppText
import com.patrykandpatrick.liftapp.ui.icons.LiftAppIcons
import com.patrykandpatrick.liftapp.ui.icons.TrendingDown
import com.patrykandpatrick.liftapp.ui.icons.TrendingUp
import com.patrykandpatrick.liftapp.ui.theme.colorScheme
import kotlin.math.abs
import kotlin.math.roundToInt

/** A fraction such as `0.08` as "+8%", and nothing where it rounds to no change. */
@Composable
internal fun ChangeIndicator(
    ratio: Double,
    modifier: Modifier = Modifier,
    isNeutral: Boolean = false,
) {
    val percent = (ratio * PERCENT).roundToInt()
    // "+0%" reads as a gain; a week that held steady has nothing to point at.
    if (percent == 0) return
    val number =
        LocalFormatter.current.formatNumber(abs(percent), format = Formatter.NumberFormat.Integer)
    ChangeIndicator(
        text = signed("$number%", percent >= 0),
        isIncrease = percent >= 0,
        isNeutral = isNeutral,
        modifier = modifier,
    )
}

/**
 * The text stays in the variant color and only the icon carries green or red: the light theme's
 * status colors are too faint to read as small text.
 */
@Composable
internal fun ChangeIndicator(
    text: String,
    isIncrease: Boolean,
    modifier: Modifier = Modifier,
    isNeutral: Boolean = false,
) {
    ChangeText(
        text = text,
        icon = if (isIncrease) LiftAppIcons.TrendingUp else LiftAppIcons.TrendingDown,
        iconTint =
            when {
                isNeutral -> colorScheme.foregroundVariant
                isIncrease -> colorScheme.green
                else -> colorScheme.red
            },
        modifier = modifier,
    )
}

@Composable
internal fun ChangeText(
    text: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(14.dp),
        )
        LiftAppText(
            text = text,
            style = typography.bodySmall,
            color = colorScheme.foregroundVariant,
        )
    }
}

/** A typographic minus rather than a hyphen, as the design system asks for. */
internal fun signed(text: String, isPositive: Boolean): String =
    if (isPositive) "+$text" else "\u2212$text"

private const val PERCENT = 100
