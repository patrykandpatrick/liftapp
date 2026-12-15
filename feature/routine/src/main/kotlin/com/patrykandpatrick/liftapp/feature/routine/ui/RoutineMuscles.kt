package com.patrykandpatrick.liftapp.feature.routine.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.liftapp.core.R
import com.patrykandpatrick.liftapp.core.model.MuscleModel
import com.patrykandpatrick.liftapp.core.ui.LiftAppModalBottomSheetWithTopAppBar
import com.patrykandpatrick.liftapp.core.ui.ListSectionTitle
import com.patrykandpatrick.liftapp.core.ui.ListSectionTitleDefaults
import com.patrykandpatrick.liftapp.core.ui.image.tierCard
import com.patrykandpatrick.liftapp.core.ui.resource.color
import com.patrykandpatrick.liftapp.core.ui.resource.labelColor
import com.patrykandpatrick.liftapp.core.ui.resource.stringRes
import com.patrykandpatrick.liftapp.domain.muscle.Muscle
import com.patrykandpatrick.liftapp.domain.muscle.MuscleTier
import com.patrykandpatrick.liftapp.domain.muscle.RoutineMuscleSets
import com.patrykandpatrick.liftapp.domain.muscle.RoutineMuscleSets.MuscleSets
import com.patrykandpatrick.liftapp.ui.component.LiftAppListItem
import com.patrykandpatrick.liftapp.ui.component.LiftAppListItemPosition
import com.patrykandpatrick.liftapp.ui.dimens.dimens
import com.patrykandpatrick.liftapp.ui.icons.ChevronRight
import com.patrykandpatrick.liftapp.ui.icons.LiftAppIcons
import com.patrykandpatrick.liftapp.ui.theme.colorScheme
import kotlin.math.floor

/**
 * The muscles a routine works, as working sets rather than tiers: a muscle is primary in one
 * exercise and secondary in the next, and the set count already weighs that in.
 */
internal fun LazyListScope.routineMusclesSection(
    muscleSets: RoutineMuscleSets,
    onMuscleClick: (Muscle) -> Unit,
) {
    if (muscleSets.worked.isEmpty() && muscleSets.steadied.isEmpty()) return
    item(key = "musclesTitle") {
        Column {
            ListSectionTitle(
                title = stringResource(R.string.muscles_worked),
                inset = ListSectionTitleDefaults.Inset.Screen,
                spacing = ListSectionTitleDefaults.Spacing.Section,
            )
            Text(
                text = stringResource(R.string.routine_muscles_description),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.foregroundVariant,
                modifier =
                    Modifier.padding(
                        start = dimens.screen.padding,
                        end = dimens.screen.padding,
                        bottom = 12.dp,
                    ),
            )
        }
    }
    if (muscleSets.worked.isNotEmpty()) {
        item(key = "workedMuscles") {
            WorkedMusclesCard(
                muscleSets = muscleSets,
                onMuscleClick = onMuscleClick,
                modifier = Modifier.padding(horizontal = dimens.screen.padding),
            )
        }
    }
    if (muscleSets.steadied.isNotEmpty()) {
        item(key = "steadiedMuscles") {
            SteadiedMusclesCard(
                steadied = muscleSets.steadied,
                onMuscleClick = onMuscleClick,
                modifier =
                    Modifier.padding(
                        start = dimens.screen.padding,
                        top = 8.dp,
                        end = dimens.screen.padding,
                    ),
            )
        }
    }
}

/** The scale beneath the shaded body diagram, from the fewest sets to [maxSets]. */
@Composable
internal fun WorkingSetsLegend(maxSets: Double, modifier: Modifier = Modifier) {
    val color = MuscleModel.Type.Primary.color
    val labelStyle = MaterialTheme.typography.labelMedium
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.routine_muscles_legend),
            style = labelStyle,
            color = colorScheme.foregroundVariant,
        )
        Spacer(Modifier.weight(1f))
        Text(text = "1", style = labelStyle, color = colorScheme.foregroundVariant)
        Box(
            Modifier.width(120.dp)
                .height(dimens.muscle.meterHeight)
                .background(
                    Brush.horizontalGradient(listOf(color.copy(alpha = .25f), color)),
                    CircleShape,
                )
        )
        Text(text = maxSets.asSetCount(), style = labelStyle, color = colorScheme.foregroundVariant)
    }
}

@Composable
private fun WorkedMusclesCard(
    muscleSets: RoutineMuscleSets,
    onMuscleClick: (Muscle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = MuscleModel.Type.Primary.color
    val muscleDimens = dimens.muscle
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .tierCard(
                    color = color,
                    surfaceColor = colorScheme.surface,
                    shape = RoundedCornerShape(muscleDimens.cardCornerSize),
                    borderWidth = muscleDimens.cardBorderWidth,
                )
                .padding(vertical = 4.dp)
    ) {
        muscleSets.worked.forEachIndexed { index, sets ->
            if (index > 0) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(color.copy(alpha = .22f)))
            }
            WorkedMuscleRow(
                sets = sets,
                maxSets = muscleSets.maxSets,
                color = color,
                onClick = { onMuscleClick(sets.muscle) },
            )
        }
    }
}

@Composable
private fun WorkedMuscleRow(sets: MuscleSets, maxSets: Double, color: Color, onClick: () -> Unit) {
    val meterHeight = 8.dp
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 52.dp)
                .padding(start = 16.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(sets.muscle.stringRes),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.width(96.dp),
        )
        Box(
            Modifier.weight(1f).height(meterHeight).background(color.copy(alpha = .2f), CircleShape)
        ) {
            Box(
                Modifier.fillMaxWidth((sets.sets / maxSets).toFloat())
                    .height(meterHeight)
                    .background(color, CircleShape)
            )
        }
        Text(
            text = workingSetCount(sets.sets),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.End,
            modifier = Modifier.width(64.dp),
        )
        Icon(
            imageVector = LiftAppIcons.ChevronRight,
            contentDescription = null,
            tint = colorScheme.foregroundVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SteadiedMusclesCard(
    steadied: List<MuscleSets>,
    onMuscleClick: (Muscle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val type = MuscleModel.Type.Tertiary
    val color = type.color
    val muscleDimens = dimens.muscle
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .tierCard(
                    color = color,
                    surfaceColor = colorScheme.surface,
                    shape = RoundedCornerShape(muscleDimens.cardCornerSize),
                    borderWidth = muscleDimens.cardBorderWidth,
                )
                .padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.routine_muscles_steadied_title),
            style = MaterialTheme.typography.labelMedium,
            color = type.labelColor,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            steadied.forEach { sets ->
                SteadiedMusclePill(
                    muscle = sets.muscle,
                    color = color,
                    onClick = { onMuscleClick(sets.muscle) },
                )
            }
        }
        Text(
            text = stringResource(R.string.routine_muscles_steadied_description),
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.foregroundVariant,
        )
    }
}

@Composable
private fun SteadiedMusclePill(muscle: Muscle, color: Color, onClick: () -> Unit) {
    val shape = CircleShape
    Row(
        modifier =
            Modifier.heightIn(min = 36.dp)
                .background(colorScheme.surface, shape)
                .border(1.dp, color.copy(alpha = .55f), shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(start = 12.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(dimens.muscle.bulletSize).background(color, CircleShape))
        Text(text = stringResource(muscle.stringRes), style = MaterialTheme.typography.bodyMedium)
        Icon(
            imageVector = LiftAppIcons.ChevronRight,
            contentDescription = null,
            tint = colorScheme.foregroundVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** Where a muscle's sets in [routineName] come from, one row per exercise that names it. */
@Composable
internal fun MuscleSetsSheet(sets: MuscleSets, routineName: String, onDismissRequest: () -> Unit) {
    LiftAppModalBottomSheetWithTopAppBar(
        onDismissRequest = onDismissRequest,
        containerColor = colorScheme.background,
        title = {
            Text(
                text = stringResource(sets.muscle.stringRes),
                style = MaterialTheme.typography.titleLarge,
            )
        },
    ) {
        Column(
            modifier =
                Modifier.verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(
                        start = dimens.screen.padding,
                        end = dimens.screen.padding,
                        bottom = 24.dp,
                    ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text =
                    if (sets.sets > 0) {
                        pluralStringResource(
                            R.plurals.muscle_sets_summary,
                            sets.sets.pluralQuantity,
                            sets.sets.asSetCount(),
                            routineName,
                        )
                    } else {
                        stringResource(R.string.muscle_sets_none, routineName)
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.foregroundVariant,
            )
            Column {
                sets.sources.forEachIndexed { index, source ->
                    LiftAppListItem(
                        title = { Text(source.exerciseName) },
                        description = { SourceDescription(source) },
                        actions = {
                            Text(
                                text = source.sets.asSetCount(),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        },
                        position = LiftAppListItemPosition(index, sets.sources.size),
                    )
                }
            }
            Row(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = stringResource(R.string.muscle_sets_total),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = workingSetCount(sets.sets),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
private fun SourceDescription(source: RoutineMuscleSets.Source) {
    val type = source.tier.modelType
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(type.nameRes),
            style = MaterialTheme.typography.labelSmall,
            color = type.labelColor,
            modifier =
                Modifier.background(type.color.copy(alpha = .16f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        Text(
            text = pluralStringResource(source.tier.sourceRes, source.setCount, source.setCount),
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.foregroundVariant,
        )
    }
}

private val MuscleTier.modelType: MuscleModel.Type
    get() =
        when (this) {
            MuscleTier.Primary -> MuscleModel.Type.Primary
            MuscleTier.Secondary -> MuscleModel.Type.Secondary
            MuscleTier.Tertiary -> MuscleModel.Type.Tertiary
        }

private val MuscleTier.sourceRes: Int
    get() =
        when (this) {
            MuscleTier.Primary -> R.plurals.muscle_source_primary
            MuscleTier.Secondary -> R.plurals.muscle_source_secondary
            MuscleTier.Tertiary -> R.plurals.muscle_source_tertiary
        }

@Composable
private fun workingSetCount(sets: Double): String =
    pluralStringResource(R.plurals.working_set_count, sets.pluralQuantity, sets.asSetCount())

/** "½ set" and "1 set" read as one; anything above, and none at all, as many. */
private val Double.pluralQuantity: Int
    get() = if (this > 0 && this <= 1) 1 else 2

/** Credits come in halves, so a count is a whole number or one and a half, written "1½". */
private fun Double.asSetCount(): String {
    val whole = floor(this).toInt()
    return when {
        this == whole.toDouble() -> whole.toString()
        whole == 0 -> "½"
        else -> "$whole½"
    }
}
