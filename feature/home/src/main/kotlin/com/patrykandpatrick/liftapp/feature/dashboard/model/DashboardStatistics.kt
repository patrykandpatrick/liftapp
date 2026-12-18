package com.patrykandpatrick.liftapp.feature.dashboard.model

import androidx.compose.runtime.Immutable
import com.patrykandpatrick.liftapp.domain.model.Name
import com.patrykandpatrick.liftapp.domain.unit.MassUnit
import java.time.LocalDate
import kotlin.time.Duration

/**
 * Totals across the workouts finished during the week the dashboard is showing, and the longer
 * views — records, consistency, block progress, strength and sets — read from the same history.
 */
@Immutable
data class DashboardStatistics(
    val volume: Double,
    val volumeUnit: MassUnit,
    val reps: Int,
    val workouts: Int,
    val timeExercised: Duration,
    /** Routine days the active plan schedules this week; null without a plan. */
    val plannedWorkouts: Int? = null,
    val change: WeekChange? = null,
    val records: List<PersonalRecord> = emptyList(),
    val consistency: TrainingConsistency? = null,
    val blockProgress: BlockProgress? = null,
    val strengthTrends: List<StrengthTrend> = emptyList(),
    val weeklySets: List<WeekSets> = emptyList(),
) {
    companion object {
        fun empty(volumeUnit: MassUnit) =
            DashboardStatistics(
                volume = 0.0,
                volumeUnit = volumeUnit,
                reps = 0,
                workouts = 0,
                timeExercised = Duration.ZERO,
            )
    }
}

/**
 * This week against last week up to the same weekday. Each ratio is a fraction (`0.08` is 8% more)
 * and is null where last week had nothing to compare against.
 */
@Immutable
data class WeekChange(
    val volume: Double?,
    val reps: Double?,
    val workouts: Int,
    val timeExercised: Double?,
)

@Immutable
data class PersonalRecord(
    val exerciseID: Long,
    val exerciseName: Name,
    val kind: Kind,
    val value: Double,
    val gain: Double,
    val massUnit: MassUnit,
) {
    enum class Kind {
        EstimatedOneRepMax,
        HeaviestWeight,
    }
}

/**
 * [dayLevels] covers [weekCount] weeks from [startDate], a day at a time: 0 for a day without a
 * workout, 1–4 for how much was done relative to the busiest day, and [FUTURE] for days still to
 * come.
 */
@Immutable
data class TrainingConsistency(
    val startDate: LocalDate,
    val weekCount: Int,
    val dayLevels: List<Int>,
    val currentStreak: Int,
    val bestStreak: Int,
    val weeklyTarget: Int,
    val isTargetFromPlan: Boolean,
    val workoutsThisWeek: Int,
    val workoutCount: Int,
) {
    companion object {
        const val FUTURE = -1
        const val MAX_LEVEL = 4
    }
}

/**
 * Where today sits in the active plan's current block. A cycle is a week only when the plan is
 * seven days long — [isWeekly] says which word to use.
 */
@Immutable
data class BlockProgress(
    val planName: String?,
    val cycleNumber: Int,
    val cycleCount: Int,
    val isWeekly: Boolean,
    val isDeload: Boolean,
    /** The block's deload cycle, 1-based, if it has one. */
    val deloadCycleNumber: Int?,
    val completedSessions: Int,
    val plannedSessions: Int,
    val missedSessions: Int,
    /** Each cycle's share done, 0–1, in order. */
    val cycleProgress: List<Float>,
)

@Immutable
data class StrengthTrend(
    val exerciseID: Long,
    val exerciseName: Name,
    /** The best estimated one-rep max of each week trained, oldest first. */
    val values: List<Double>,
    val change: Double,
    val massUnit: MassUnit,
) {
    val current: Double
        get() = values.last()
}

@Immutable
data class WeekSets(
    val startDate: LocalDate,
    val sets: Int,
    val isDeload: Boolean,
    val isCurrent: Boolean,
)
