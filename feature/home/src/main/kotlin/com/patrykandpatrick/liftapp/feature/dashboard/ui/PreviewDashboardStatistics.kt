package com.patrykandpatrick.liftapp.feature.dashboard.ui

import com.patrykandpatrick.liftapp.domain.model.Name
import com.patrykandpatrick.liftapp.domain.unit.MassUnit
import com.patrykandpatrick.liftapp.feature.dashboard.model.BlockProgress
import com.patrykandpatrick.liftapp.feature.dashboard.model.DashboardStatistics
import com.patrykandpatrick.liftapp.feature.dashboard.model.PersonalRecord
import com.patrykandpatrick.liftapp.feature.dashboard.model.StrengthTrend
import com.patrykandpatrick.liftapp.feature.dashboard.model.TrainingConsistency
import com.patrykandpatrick.liftapp.feature.dashboard.model.WeekChange
import com.patrykandpatrick.liftapp.feature.dashboard.model.WeekSets
import java.time.LocalDate
import kotlin.time.Duration.Companion.minutes

private val previewWeekStart = LocalDate.of(2026, 12, 14)

internal val PreviewDashboardStatistics =
    DashboardStatistics(
        volume = 12_480.0,
        volumeUnit = MassUnit.Kilograms,
        reps = 412,
        workouts = 3,
        timeExercised = 226.minutes,
        plannedWorkouts = 4,
        change = WeekChange(volume = 0.08, reps = 0.03, workouts = 1, timeExercised = -0.05),
        records =
            listOf(
                PersonalRecord(
                    1,
                    Name.Raw("Bench press"),
                    PersonalRecord.Kind.EstimatedOneRepMax,
                    102.5,
                    2.5,
                    MassUnit.Kilograms,
                ),
                PersonalRecord(
                    2,
                    Name.Raw("Pull-up"),
                    PersonalRecord.Kind.EstimatedOneRepMax,
                    112.0,
                    3.0,
                    MassUnit.Kilograms,
                ),
                PersonalRecord(
                    3,
                    Name.Raw("Romanian deadlift"),
                    PersonalRecord.Kind.HeaviestWeight,
                    120.0,
                    5.0,
                    MassUnit.Kilograms,
                ),
                PersonalRecord(
                    4,
                    Name.Raw("Lateral raise"),
                    PersonalRecord.Kind.HeaviestWeight,
                    14.0,
                    2.0,
                    MassUnit.Kilograms,
                ),
            ),
        consistency =
            TrainingConsistency(
                startDate = previewWeekStart.minusWeeks(15),
                weekCount = 16,
                dayLevels =
                    List(16 * 7) { index ->
                        when {
                            index >= 15 * 7 + 5 -> TrainingConsistency.FUTURE
                            index % 7 in setOf(1, 3, 6) -> 0
                            else -> 1 + index % 4
                        }
                    },
                currentStreak = 9,
                bestStreak = 9,
                weeklyTarget = 4,
                isTargetFromPlan = true,
                workoutsThisWeek = 3,
                workoutCount = 52,
            ),
        blockProgress =
            BlockProgress(
                planName = "Hypertrophy",
                cycleNumber = 3,
                cycleCount = 5,
                isWeekly = true,
                isDeload = false,
                deloadCycleNumber = 5,
                completedSessions = 11,
                plannedSessions = 20,
                missedSessions = 0,
                cycleProgress = listOf(1f, 1f, 0.75f, 0f, 0f),
            ),
        strengthTrends =
            listOf(
                StrengthTrend(
                    1,
                    Name.Raw("Bench press"),
                    listOf(92.0, 93.0, 95.0, 94.0, 97.0, 99.0, 102.5),
                    0.11,
                    MassUnit.Kilograms,
                ),
                StrengthTrend(
                    5,
                    Name.Raw("Squat"),
                    listOf(120.0, 122.0, 125.0, 127.0, 130.0, 133.0, 136.0),
                    0.13,
                    MassUnit.Kilograms,
                ),
                StrengthTrend(
                    6,
                    Name.Raw("Overhead press"),
                    listOf(55.0, 56.0, 56.0, 57.0, 58.0, 60.0),
                    0.09,
                    MassUnit.Kilograms,
                ),
            ),
        weeklySets =
            listOf(38, 42, 45, 40, 48, 51, 24, 36).mapIndexed { index, sets ->
                WeekSets(
                    startDate = previewWeekStart.minusWeeks(7L - index),
                    sets = sets,
                    isDeload = index == 6,
                    isCurrent = index == 7,
                )
            },
    )
