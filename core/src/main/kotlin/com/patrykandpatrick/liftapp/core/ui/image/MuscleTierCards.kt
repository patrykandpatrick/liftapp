package com.patrykandpatrick.liftapp.core.ui.image

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.liftapp.core.R
import com.patrykandpatrick.liftapp.core.model.MuscleModel
import com.patrykandpatrick.liftapp.core.preview.PreviewTheme
import com.patrykandpatrick.liftapp.core.ui.ListSectionTitle
import com.patrykandpatrick.liftapp.core.ui.ListSectionTitleDefaults
import com.patrykandpatrick.liftapp.core.ui.resource.color
import com.patrykandpatrick.liftapp.core.ui.resource.labelColor
import com.patrykandpatrick.liftapp.domain.muscle.Muscle
import com.patrykandpatrick.liftapp.domain.muscle.MuscleVolume
import com.patrykandpatrick.liftapp.ui.dimens.dimens
import com.patrykandpatrick.liftapp.ui.preview.LightAndDarkThemePreview
import com.patrykandpatrick.liftapp.ui.theme.colorScheme

/** The card a muscle tier is drawn on: [color] fading from the top, with a border of it. */
fun Modifier.tierCard(color: Color, surfaceColor: Color, shape: Shape, borderWidth: Dp): Modifier =
    background(color = surfaceColor, shape = shape)
        .background(
            brush =
                Brush.verticalGradient(listOf(color.copy(alpha = .14f), color.copy(alpha = .04f))),
            shape = shape,
        )
        .border(width = borderWidth, color = color.copy(alpha = .55f), shape = shape)

/** Adds a "Muscles worked" heading and [MuscleTierCards], or nothing when [muscles] is empty. */
fun LazyListScope.muscleTiersSection(muscles: List<MuscleModel>) {
    if (muscles.isEmpty()) return
    item(key = "muscleTiersTitle") {
        ListSectionTitle(
            title = stringResource(R.string.muscles_worked),
            inset = ListSectionTitleDefaults.Inset.Screen,
            spacing = ListSectionTitleDefaults.Spacing.Section,
        )
    }
    item(key = "muscleTiers") {
        MuscleTierCards(
            muscles = muscles,
            modifier = Modifier.padding(horizontal = dimens.screen.padding),
        )
    }
}

/**
 * One card per muscle tier, side by side and of equal height. Each card's meter shows the volume a
 * set credits to the tier's muscles, as `MuscleVolume` counts it.
 */
@Composable
fun MuscleTierCards(muscles: List<MuscleModel>, modifier: Modifier = Modifier) {
    val tiers =
        remember(muscles) {
            val musclesByType = muscles.groupBy { it.type }
            MuscleModel.Type.entries.mapNotNull { type -> musclesByType[type]?.let { type to it } }
        }
    if (tiers.isEmpty()) return

    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tiers.forEach { (type, tierMuscles) ->
            MuscleTierCard(
                type = type,
                muscles = tierMuscles,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun MuscleTierCard(
    type: MuscleModel.Type,
    muscles: List<MuscleModel>,
    modifier: Modifier = Modifier,
) {
    val muscleDimens = dimens.muscle
    val tierColor = type.color
    val labelColor = type.labelColor
    val shape = RoundedCornerShape(muscleDimens.cardCornerSize)

    Column(
        modifier =
            modifier
                .tierCard(
                    color = tierColor,
                    surfaceColor = colorScheme.surface,
                    shape = shape,
                    borderWidth = muscleDimens.cardBorderWidth,
                )
                .padding(start = 10.dp, top = 12.dp, end = 10.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(type.nameRes),
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            muscles.forEach { muscle -> BulletedMuscle(muscle = muscle, bulletColor = tierColor) }
        }
        Spacer(modifier = Modifier.weight(1f))
        VolumeCreditMeter(type = type, tierColor = tierColor, labelColor = labelColor)
    }
}

@Composable
private fun BulletedMuscle(muscle: MuscleModel, bulletColor: Color) {
    val textStyle = MaterialTheme.typography.bodyMedium
    // The bullet sits beside the first line, so a wrapped name stays indented under it.
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier.height(with(LocalDensity.current) { textStyle.lineHeight.toDp() }),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(dimens.muscle.bulletSize).background(bulletColor, CircleShape))
        }
        Text(
            text = stringResource(muscle.nameRes),
            style = textStyle,
            color = colorScheme.foreground,
        )
    }
}

@Composable
private fun VolumeCreditMeter(type: MuscleModel.Type, tierColor: Color, labelColor: Color) {
    val meterHeight = dimens.muscle.meterHeight
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .height(meterHeight)
                    .background(tierColor.copy(alpha = .2f), CircleShape)
        ) {
            if (type.volumeCredit > 0) {
                Box(
                    Modifier.fillMaxWidth(type.volumeCredit.toFloat())
                        .height(meterHeight)
                        .background(tierColor, CircleShape)
                )
            }
        }
        Text(
            text = stringResource(type.volumeCreditRes),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
        )
    }
}

private val MuscleModel.Type.volumeCredit: Double
    get() =
        when (this) {
            MuscleModel.Type.Primary -> MuscleVolume.DIRECT
            MuscleModel.Type.Secondary -> MuscleVolume.INDIRECT
            MuscleModel.Type.Tertiary -> 0.0
        }

@get:StringRes
private val MuscleModel.Type.volumeCreditRes: Int
    get() =
        when (this) {
            MuscleModel.Type.Primary -> R.string.muscle_volume_credit_full
            MuscleModel.Type.Secondary -> R.string.muscle_volume_credit_half
            MuscleModel.Type.Tertiary -> R.string.muscle_volume_credit_none
        }

@LightAndDarkThemePreview
@Composable
private fun MuscleTierCardsPreview() {
    PreviewTheme {
        MuscleTierCards(
            muscles =
                MuscleModel.create(
                    primaryMuscles = listOf(Muscle.LowerBack, Muscle.Glutes, Muscle.Hamstrings),
                    secondaryMuscles = listOf(Muscle.Quadriceps),
                    tertiaryMuscles =
                        listOf(Muscle.Abs, Muscle.Forearms, Muscle.Lats, Muscle.Traps),
                ),
            modifier = Modifier.padding(16.dp),
        )
    }
}
