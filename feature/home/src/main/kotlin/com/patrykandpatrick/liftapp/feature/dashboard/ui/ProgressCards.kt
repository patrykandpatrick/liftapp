package com.patrykandpatrick.liftapp.feature.dashboard.ui

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.liftapp.core.R
import com.patrykandpatrick.liftapp.core.chart.Sparkline
import com.patrykandpatrick.liftapp.core.chart.runSparklineTransaction
import com.patrykandpatrick.liftapp.core.format.LocalFormatter
import com.patrykandpatrick.liftapp.core.model.getDisplayName
import com.patrykandpatrick.liftapp.core.preview.PreviewTheme
import com.patrykandpatrick.liftapp.domain.date.DAYS_IN_WEEK
import com.patrykandpatrick.liftapp.domain.format.Formatter
import com.patrykandpatrick.liftapp.feature.dashboard.model.Action
import com.patrykandpatrick.liftapp.feature.dashboard.model.BlockProgress
import com.patrykandpatrick.liftapp.feature.dashboard.model.DashboardHistory
import com.patrykandpatrick.liftapp.feature.dashboard.model.PersonalRecord
import com.patrykandpatrick.liftapp.feature.dashboard.model.StrengthTrend
import com.patrykandpatrick.liftapp.feature.dashboard.model.TrainingConsistency
import com.patrykandpatrick.liftapp.feature.dashboard.model.WeekSets
import com.patrykandpatrick.liftapp.navigation.Routes
import com.patrykandpatrick.liftapp.ui.component.LiftAppBackground
import com.patrykandpatrick.liftapp.ui.component.LiftAppCard
import com.patrykandpatrick.liftapp.ui.component.LiftAppCardDefaults
import com.patrykandpatrick.liftapp.ui.component.LiftAppText
import com.patrykandpatrick.liftapp.ui.icons.BadgeCheck
import com.patrykandpatrick.liftapp.ui.icons.ChevronRight
import com.patrykandpatrick.liftapp.ui.icons.Dumbbell
import com.patrykandpatrick.liftapp.ui.icons.History
import com.patrykandpatrick.liftapp.ui.icons.LiftAppIcons
import com.patrykandpatrick.liftapp.ui.icons.TreePalm
import com.patrykandpatrick.liftapp.ui.preview.LightAndDarkThemePreview
import com.patrykandpatrick.liftapp.ui.theme.colorScheme
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Shows the three biggest gains and counts the rest, each row opening its exercise. */
@Composable
internal fun RecordsCard(
    records: List<PersonalRecord>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatter = LocalFormatter.current
    LiftAppCard(
        colors = LiftAppCardDefaults.tonalCardColors,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LiftAppIcons.BadgeCheck, contentDescription = null, tint = colorScheme.primary)
            LiftAppText(
                text =
                    pluralStringResource(
                        R.plurals.dashboard_records_title,
                        records.size,
                        records.size,
                    ),
                style = typography.titleMedium,
            )
        }
        records.take(VISIBLE_RECORDS).forEach { record ->
            ClickableRow(
                onClick = { onAction(Action.Navigate(Routes.Exercise.details(record.exerciseID))) }
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    LiftAppText(
                        text = record.exerciseName.getDisplayName(),
                        style = typography.bodyLarge,
                    )
                    LiftAppText(
                        text =
                            stringResource(
                                when (record.kind) {
                                    PersonalRecord.Kind.EstimatedOneRepMax ->
                                        R.string.dashboard_record_one_rep_max
                                    PersonalRecord.Kind.HeaviestWeight ->
                                        R.string.dashboard_record_heaviest
                                }
                            ),
                        style = typography.bodySmall,
                        color = colorScheme.foregroundVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    LiftAppText(
                        text = formatter.formatWeight(record.value.toTenths(), record.massUnit),
                        style = typography.labelLarge,
                    )
                    ChangeIndicator(
                        text =
                            signed(
                                formatter.formatWeight(record.gain.toTenths(), record.massUnit),
                                true,
                            ),
                        isIncrease = true,
                    )
                }
            }
        }
        val hidden = records.size - VISIBLE_RECORDS
        if (hidden > 0) {
            LiftAppText(
                text = pluralStringResource(R.plurals.dashboard_records_more, hidden, hidden),
                style = typography.bodySmall,
                color = colorScheme.foregroundVariant,
            )
        }
    }
}

@Composable
internal fun BlockProgressCard(progress: BlockProgress, modifier: Modifier = Modifier) {
    LiftAppCard(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        val position =
            when {
                progress.isDeload && progress.isWeekly ->
                    stringResource(R.string.dashboard_block_deload_week)
                progress.isDeload -> stringResource(R.string.dashboard_block_deload_cycle)
                progress.isWeekly ->
                    stringResource(
                        R.string.dashboard_block_week,
                        progress.cycleNumber,
                        progress.cycleCount,
                    )
                else ->
                    stringResource(
                        R.string.dashboard_block_cycle,
                        progress.cycleNumber,
                        progress.cycleCount,
                    )
            }
        Row(verticalAlignment = Alignment.CenterVertically) {
            LiftAppText(
                text = listOfNotNull(progress.planName, position).joinToString(" · "),
                style = typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            LiftAppText(
                text =
                    stringResource(
                        R.string.dashboard_block_sessions,
                        progress.completedSessions,
                        progress.plannedSessions,
                    ),
                style = typography.bodySmall,
                color = colorScheme.foregroundVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            progress.cycleProgress.forEachIndexed { index, share ->
                CycleSegment(share = share, isDeload = index + 1 == progress.deloadCycleNumber)
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val missed = progress.missedSessions
            LiftAppText(
                text =
                    when {
                        progress.isDeload -> stringResource(R.string.dashboard_block_deload_hint)
                        missed > 0 ->
                            pluralStringResource(R.plurals.dashboard_block_missed, missed, missed)
                        else -> stringResource(R.string.dashboard_block_none_missed)
                    },
                style = typography.bodySmall,
                color = colorScheme.foregroundVariant,
                modifier = Modifier.weight(1f),
            )
            val deload = progress.deloadCycleNumber
            if (deload != null && !progress.isDeload) {
                ChangeText(
                    text =
                        stringResource(
                            if (progress.isWeekly) R.string.dashboard_block_deload_in_week
                            else R.string.dashboard_block_deload_in_cycle,
                            deload,
                        ),
                    icon = LiftAppIcons.TreePalm,
                    iconTint = colorScheme.foregroundVariant,
                )
            }
        }
    }
}

@Composable
private fun RowScope.CycleSegment(share: Float, isDeload: Boolean) {
    val track = colorScheme.outline.copy(alpha = TRACK_ALPHA)
    val outline = colorScheme.outline
    val fill = colorScheme.primary
    Canvas(modifier = Modifier.weight(1f).height(8.dp)) {
        val radius = CornerRadius(size.height / 2)
        if (isDeload && share == 0f) {
            drawRoundRect(
                color = outline,
                cornerRadius = radius,
                style = Stroke(width = 1.dp.toPx()),
            )
        } else {
            drawRoundRect(color = track, cornerRadius = radius)
        }
        if (share > 0f) {
            drawRoundRect(
                color = fill,
                size = Size(size.width * share.coerceAtMost(1f), size.height),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
internal fun ConsistencyCard(
    consistency: TrainingConsistency,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatter = LocalFormatter.current
    LiftAppCard(
        onClick = { onAction(Action.Navigate(Routes.Journal)) },
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        val (title, subtitle) = consistency.headline()
        CardHeader(title = title, subtitle = subtitle, large = true, showChevron = true)
        Heatmap(consistency = consistency)
        Row(verticalAlignment = Alignment.CenterVertically) {
            val workouts =
                pluralStringResource(
                    R.plurals.dashboard_consistency_workouts,
                    consistency.workoutCount,
                    consistency.workoutCount,
                    consistency.weekCount,
                )
            val average =
                formatter.formatNumber(
                    (consistency.workoutCount * 10.0 / consistency.weekCount).roundToInt() / 10.0,
                    format = Formatter.NumberFormat.Decimal,
                )
            LiftAppText(
                text = stringResource(R.string.dashboard_consistency_average, workouts, average),
                style = typography.labelSmall,
                color = colorScheme.foregroundVariant,
                modifier = Modifier.weight(1f),
            )
            HeatmapLegend()
        }
    }
}

@Composable
private fun TrainingConsistency.headline(): Pair<String, String> =
    when {
        currentStreak > 0 ->
            pluralStringResource(R.plurals.dashboard_streak_weeks, currentStreak, currentStreak) to
                stringResource(
                    if (isTargetFromPlan) R.string.dashboard_streak_target_plan
                    else R.string.dashboard_streak_target_any
                )
        bestStreak > 0 ->
            stringResource(R.string.dashboard_streak_new) to
                pluralStringResource(R.plurals.dashboard_streak_best, bestStreak, bestStreak)
        else ->
            stringResource(R.string.dashboard_streak_starts) to
                stringResource(R.string.dashboard_streak_progress, workoutsThisWeek, weeklyTarget)
    }

/** Weeks run left to right and days top to bottom, so a column is one week. */
@Composable
private fun Heatmap(consistency: TrainingConsistency, modifier: Modifier = Modifier) {
    val empty = colorScheme.outline.copy(alpha = TRACK_ALPHA)
    val future = colorScheme.outline.copy(alpha = FUTURE_ALPHA)
    val primary = colorScheme.primary
    val labelStyle = typography.labelSmall.copy(color = colorScheme.foregroundVariant)
    val textMeasurer = rememberTextMeasurer()
    val monthLabels =
        remember(consistency.startDate, consistency.weekCount) {
            (0 until consistency.weekCount).mapNotNull { week ->
                val weekStart = consistency.startDate.plusWeeks(week.toLong())
                val weekEnd = weekStart.plusDays(DAYS_IN_WEEK - 1L)
                // A label goes on the column holding the first of the month.
                if (week == 0 || weekStart.month != weekEnd.month || weekStart.dayOfMonth == 1) {
                    week to weekEnd.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                } else {
                    null
                }
            }
        }
    val columns = consistency.weekCount
    val gap = 4.dp
    val labelHeight = 20.dp

    // The height follows from the width, which a card measuring its content intrinsically cannot
    // ask a BoxWithConstraints for, so a layout modifier works it out instead.
    Canvas(
        modifier =
            modifier.fillMaxWidth().layout { measurable, constraints ->
                // Unbounded when a parent asks how wide it would like to be; a comfortable cell
                // size answers that.
                val width =
                    if (constraints.hasBoundedWidth) constraints.maxWidth
                    else (PreferredCellSize * columns + gap * (columns - 1)).roundToPx()
                val cell = (width - gap.roundToPx() * (columns - 1)) / columns.toFloat()
                val height =
                    labelHeight.roundToPx() +
                        (cell * DAYS_IN_WEEK + gap.toPx() * (DAYS_IN_WEEK - 1)).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(width, height) { placeable.place(0, 0) }
            }
    ) {
        val gapPx = gap.toPx()
        val cellPx = (size.width - gapPx * (columns - 1)) / columns
        val top = labelHeight.toPx()
        val radius = CornerRadius(4.dp.toPx())
        var lastLabelEnd = Float.NEGATIVE_INFINITY
        monthLabels.forEach { (week, label) ->
            val x = week * (cellPx + gapPx)
            // The first column can belong to the tail of a month; skip a label that would run
            // into the next one.
            val layout = textMeasurer.measure(label, labelStyle)
            if (x >= lastLabelEnd) {
                drawText(layout, topLeft = Offset(x, 0f))
                lastLabelEnd = x + layout.size.width + gapPx * 2
            }
        }
        val cellSize = Size(cellPx, cellPx)
        consistency.dayLevels.forEachIndexed { index, level ->
            val offset =
                Offset(
                    x = index / DAYS_IN_WEEK * (cellPx + gapPx),
                    y = top + index % DAYS_IN_WEEK * (cellPx + gapPx),
                )
            when (level) {
                TrainingConsistency.FUTURE ->
                    drawRoundRect(
                        color = future,
                        topLeft = offset,
                        size = cellSize,
                        cornerRadius = radius,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                0 ->
                    drawRoundRect(
                        color = empty,
                        topLeft = offset,
                        size = cellSize,
                        cornerRadius = radius,
                    )
                else ->
                    drawRoundRect(
                        color = primary.copy(alpha = levelAlpha(level)),
                        topLeft = offset,
                        size = cellSize,
                        cornerRadius = radius,
                    )
            }
        }
    }
}

@Composable
private fun HeatmapLegend() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendText(stringResource(R.string.dashboard_consistency_less))
        listOf(0, 2, TrainingConsistency.MAX_LEVEL).forEach { level ->
            val color =
                if (level == 0) colorScheme.outline.copy(alpha = TRACK_ALPHA)
                else colorScheme.primary.copy(alpha = levelAlpha(level))
            Canvas(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp))) { drawRect(color) }
        }
        LegendText(stringResource(R.string.dashboard_consistency_more))
    }
}

@Composable
private fun LegendText(text: String) {
    LiftAppText(text = text, style = typography.labelSmall, color = colorScheme.foregroundVariant)
}

private fun levelAlpha(level: Int): Float =
    LEVEL_ALPHAS[(level - 1).coerceIn(0, LEVEL_ALPHAS.lastIndex)]

@Composable
internal fun StrengthCard(
    trends: List<StrengthTrend>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatter = LocalFormatter.current
    LiftAppCard(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        CardHeader(
            title = stringResource(R.string.dashboard_strength_title),
            subtitle =
                stringResource(
                    R.string.dashboard_strength_subtitle,
                    DashboardHistory.STRENGTH_WEEKS,
                ),
            icon = LiftAppIcons.Dumbbell,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        trends.forEach { trend ->
            ClickableRow(
                onClick = { onAction(Action.Navigate(Routes.Exercise.details(trend.exerciseID))) }
            ) {
                LiftAppText(
                    text = trend.exerciseName.getDisplayName(),
                    style = typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                TrendSparkline(values = trend.values)
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(80.dp)) {
                    LiftAppText(
                        text = formatter.formatWeight(trend.current.toTenths(), trend.massUnit),
                        style = typography.labelLarge,
                    )
                    ChangeIndicator(ratio = trend.change)
                }
            }
        }
    }
}

@Composable
private fun TrendSparkline(values: List<Double>) {
    val modelProducer = remember { CartesianChartModelProducer() }
    LaunchedEffect(values) { modelProducer.runSparklineTransaction(values) }
    Sparkline(
        modelProducer = modelProducer,
        showLatestPoint = true,
        pointInnerColor = colorScheme.surface,
        modifier = Modifier.width(88.dp).height(32.dp),
    )
}

@Composable
internal fun WeeklySetsCard(weeks: List<WeekSets>, modifier: Modifier = Modifier) {
    val formatter = LocalFormatter.current
    val current = weeks.lastOrNull()?.sets ?: 0
    val most = weeks.maxOf { it.sets }.coerceAtLeast(1)
    val shortDate = remember {
        val locale = Locale.getDefault()
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
    }
    LiftAppCard(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        CardHeader(
            title = stringResource(R.string.dashboard_sets_title),
            subtitle =
                stringResource(R.string.dashboard_sets_subtitle, DashboardHistory.SETS_WEEKS),
            icon = LiftAppIcons.History,
        ) {
            Column(horizontalAlignment = Alignment.End) {
                LiftAppText(
                    text = formatter.formatNumber(current, format = Formatter.NumberFormat.Integer),
                    style = typography.labelLarge,
                )
                LiftAppText(
                    text = stringResource(R.string.dashboard_sets_this_week),
                    style = typography.bodySmall,
                    color = colorScheme.foregroundVariant,
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().height(112.dp),
        ) {
            weeks.forEachIndexed { index, week ->
                val label =
                    when {
                        week.isCurrent -> stringResource(R.string.dashboard_sets_now)
                        // The week before "Now" is left blank so the two labels do not meet.
                        index % 2 == 0 && index < weeks.lastIndex - 1 ->
                            shortDate.format(week.startDate)
                        else -> ""
                    }
                SetsBar(week = week, fraction = week.sets.toFloat() / most, label = label)
            }
        }
    }
}

@Composable
private fun RowScope.SetsBar(week: WeekSets, fraction: Float, label: String) {
    val color =
        if (week.isDeload) colorScheme.primary.copy(alpha = DELOAD_ALPHA) else colorScheme.primary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
        modifier = Modifier.weight(1f).fillMaxHeight(),
    ) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Canvas(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(fraction.coerceAtLeast(MIN_BAR))
            ) {
                drawRoundRect(color = color, cornerRadius = CornerRadius(6.dp.toPx()))
            }
        }
        LiftAppText(
            text = label,
            style = typography.labelSmall,
            color = colorScheme.foregroundVariant,
            maxLines = 1,
            softWrap = false,
            // Only every other bar is labelled, so a label may run into the blank one beside it.
            modifier = Modifier.wrapContentWidth(unbounded = true),
        )
    }
}

@Composable
private fun CardHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    large: Boolean = false,
    showChevron: Boolean = false,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = if (large) Alignment.Top else Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (icon != null) Icon(imageVector = icon, contentDescription = null)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            LiftAppText(
                text = title,
                style = if (large) typography.headlineSmall else typography.titleMedium,
            )
            LiftAppText(
                text = subtitle,
                style = typography.labelMedium,
                color = colorScheme.foregroundVariant,
            )
        }
        trailing()
        if (showChevron) {
            Icon(
                imageVector = LiftAppIcons.ChevronRight,
                contentDescription = null,
                tint = colorScheme.foregroundVariant,
            )
        }
    }
}

@Composable
private fun ColumnScope.ClickableRow(
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onClick),
        content = content,
    )
}

/** Estimated one-rep maxes are estimates: a second decimal claims precision they do not have. */
private fun Double.toTenths(): Double = (this * 10).roundToInt() / 10.0

private const val VISIBLE_RECORDS = 3
private val PreferredCellSize = 16.dp
private const val TRACK_ALPHA = 0.28f
private const val FUTURE_ALPHA = 0.6f
private const val DELOAD_ALPHA = 0.35f
private const val MIN_BAR = 0.04f
private val LEVEL_ALPHAS = listOf(0.3f, 0.55f, 0.8f, 1f)

@LightAndDarkThemePreview
@Composable
private fun ProgressCardsPreview() {
    PreviewTheme {
        LiftAppBackground {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                RecordsCard(records = PreviewDashboardStatistics.records, onAction = {})
                BlockProgressCard(progress = PreviewDashboardStatistics.blockProgress!!)
                ConsistencyCard(
                    consistency = PreviewDashboardStatistics.consistency!!,
                    onAction = {},
                )
            }
        }
    }
}

@LightAndDarkThemePreview
@Composable
private fun TrendCardsPreview() {
    PreviewTheme {
        LiftAppBackground {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                StrengthCard(trends = PreviewDashboardStatistics.strengthTrends, onAction = {})
                WeeklySetsCard(weeks = PreviewDashboardStatistics.weeklySets)
            }
        }
    }
}
