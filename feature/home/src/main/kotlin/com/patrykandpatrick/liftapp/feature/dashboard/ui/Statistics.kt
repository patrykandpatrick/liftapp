package com.patrykandpatrick.liftapp.feature.dashboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.liftapp.core.R
import com.patrykandpatrick.liftapp.core.format.LocalFormatter
import com.patrykandpatrick.liftapp.core.preview.PreviewTheme
import com.patrykandpatrick.liftapp.domain.format.Formatter
import com.patrykandpatrick.liftapp.domain.unit.MassUnit
import com.patrykandpatrick.liftapp.feature.dashboard.model.DashboardStatistics
import com.patrykandpatrick.liftapp.feature.dashboard.model.WeekChange
import com.patrykandpatrick.liftapp.ui.VerticalGrid
import com.patrykandpatrick.liftapp.ui.component.LiftAppBackground
import com.patrykandpatrick.liftapp.ui.component.LiftAppText
import com.patrykandpatrick.liftapp.ui.dimens.dimens
import com.patrykandpatrick.liftapp.ui.icons.CalendarDays
import com.patrykandpatrick.liftapp.ui.icons.LiftAppIcons
import com.patrykandpatrick.liftapp.ui.preview.LightAndDarkThemePreview
import com.patrykandpatrick.liftapp.ui.theme.colorScheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.time.Duration.Companion.minutes

/**
 * The arrangements match [Shortcuts] so that the two grids line up: same gutters, and the same cell
 * sizing, which keeps their column counts equal at every width.
 */
@Composable
internal fun Statistics(
    statistics: DashboardStatistics,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
) {
    val formatter = LocalFormatter.current
    val change = statistics.change

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        VerticalGrid(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(RowSpacing),
        ) {
            Item(
                value = formatter.formatWeight(statistics.volume, statistics.volumeUnit),
                label = stringResource(R.string.dashboard_statistics_lifted),
            ) {
                change?.volume?.let { ChangeIndicator(ratio = it) }
            }
            Item(
                value =
                    formatter.formatNumber(
                        statistics.reps,
                        format = Formatter.NumberFormat.Integer,
                    ),
                label = stringResource(R.string.dashboard_statistics_reps),
            ) {
                change?.reps?.let { ChangeIndicator(ratio = it) }
            }
            WorkoutsItem(statistics = statistics, change = change)
            Item(
                value = formatter.formatDurationWithUnits(statistics.timeExercised),
                label = stringResource(R.string.dashboard_statistics_time_exercised),
            ) {
                // Less time is not worse training, so this one is never colored.
                change?.timeExercised?.let { ChangeIndicator(ratio = it, isNeutral = true) }
            }
        }

        val caption =
            when {
                change != null ->
                    stringResource(
                        R.string.dashboard_statistics_compared,
                        today.dayOfWeek.displayName(),
                    )
                statistics.workouts == 0 && statistics.consistency != null ->
                    stringResource(R.string.dashboard_statistics_no_change_yet)
                else -> null
            }
        if (caption != null) {
            LiftAppText(
                text = caption,
                style = typography.bodySmall,
                color = colorScheme.foregroundVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WorkoutsItem(statistics: DashboardStatistics, change: WeekChange?) {
    val formatter = LocalFormatter.current
    val planned = statistics.plannedWorkouts
    val count = formatter.formatNumber(statistics.workouts, format = Formatter.NumberFormat.Integer)
    val value =
        if (planned == null) {
            buildAnnotatedString { append(count) }
        } else {
            buildAnnotatedString {
                append(count)
                append(' ')
                withStyle(
                    SpanStyle(
                        fontSize = typography.titleMedium.fontSize,
                        color = colorScheme.foregroundVariant,
                    )
                ) {
                    append(stringResource(R.string.dashboard_statistics_of_planned, planned))
                }
            }
        }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LiftAppText(text = value, style = typography.headlineMedium)
        Label(stringResource(R.string.dashboard_statistics_workouts))
        val left = planned?.minus(statistics.workouts)
        when {
            left != null && left > 0 ->
                ChangeText(
                    text =
                        pluralStringResource(
                            R.plurals.dashboard_statistics_planned_left,
                            left,
                            left,
                        ),
                    icon = LiftAppIcons.CalendarDays,
                    iconTint = colorScheme.foregroundVariant,
                )
            change != null && change.workouts != 0 ->
                ChangeIndicator(
                    text =
                        signed(
                            formatter.formatNumber(
                                kotlin.math.abs(change.workouts),
                                format = Formatter.NumberFormat.Integer,
                            ),
                            change.workouts > 0,
                        ),
                    isIncrease = change.workouts > 0,
                )
        }
    }
}

/**
 * The cells carry no padding of their own: they are bare text, so the room between rows is what
 * separates them, and padding as well would leave the component looking hollow.
 */
private val RowSpacing = 24.dp

/** Matches the value and caption treatment used by the 1RM calculator. */
@Composable
private fun Item(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    change: @Composable () -> Unit = {},
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier,
    ) {
        LiftAppText(text = value, style = typography.headlineMedium)
        Label(label)
        change()
    }
}

@Composable
private fun Label(text: String) {
    LiftAppText(text = text, style = typography.bodyMedium, color = colorScheme.foregroundVariant)
}

private fun DayOfWeek.displayName(): String = getDisplayName(TextStyle.FULL, Locale.getDefault())

@LightAndDarkThemePreview
@Composable
private fun StatisticsPreview() {
    PreviewTheme {
        LiftAppBackground {
            Statistics(
                statistics =
                    DashboardStatistics(
                        volume = 12_480.0,
                        volumeUnit = MassUnit.Kilograms,
                        reps = 412,
                        workouts = 3,
                        timeExercised = 226.minutes,
                        plannedWorkouts = 4,
                        change =
                            WeekChange(
                                volume = 0.08,
                                reps = 0.03,
                                workouts = 1,
                                timeExercised = -0.05,
                            ),
                    ),
                modifier =
                    Modifier.padding(
                        start = dimens.screen.padding,
                        top = 8.dp,
                        end = dimens.screen.padding,
                        bottom = 16.dp,
                    ),
            )
        }
    }
}
