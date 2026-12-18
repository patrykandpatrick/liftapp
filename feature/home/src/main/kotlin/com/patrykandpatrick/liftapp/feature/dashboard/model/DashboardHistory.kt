package com.patrykandpatrick.liftapp.feature.dashboard.model

import com.patrykandpatrick.liftapp.domain.date.DAYS_IN_WEEK
import com.patrykandpatrick.liftapp.domain.exercise.ExerciseType
import com.patrykandpatrick.liftapp.domain.exerciseset.OneRepMaxCalculator
import com.patrykandpatrick.liftapp.domain.model.Name
import com.patrykandpatrick.liftapp.domain.plan.ActivePlan
import com.patrykandpatrick.liftapp.domain.plan.Plan
import com.patrykandpatrick.liftapp.domain.plan.PlanSchedule
import com.patrykandpatrick.liftapp.domain.unit.MassUnit
import com.patrykandpatrick.liftapp.domain.workout.ExerciseSet
import com.patrykandpatrick.liftapp.domain.workout.Workout
import java.time.Duration as JavaDuration
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.max
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Everything the dashboard reports, read from one window of finished workouts: [HISTORY_WEEKS]
 * weeks ending with the week that holds [today], which starts on [weekStart].
 *
 * Records are measured against that window rather than against all history, so a lift that beats
 * its best of the last year counts as a record even if an older session went heavier. Reading every
 * workout ever logged on each change was not worth that difference.
 */
internal class DashboardHistory(
    workouts: List<Workout>,
    private val today: LocalDate,
    private val weekStart: LocalDate,
    private val massUnit: MassUnit,
    private val convertMass: (from: MassUnit, value: Double) -> Double,
    private val activePlan: Pair<ActivePlan, Plan>? = null,
) {
    private val workouts = workouts.filter { it.endDate != null }

    private val schedule: PlanSchedule? = activePlan?.let { (selection, plan) ->
        PlanSchedule(selection.startDate, plan.items.size, selection.cycleCount)
    }

    private val weekEnd = weekStart.plusDays(DAYS_IN_WEEK.toLong())

    fun statistics(): DashboardStatistics {
        val thisWeek = workoutsIn(weekStart, weekEnd)
        return totalsOf(thisWeek)
            .copy(
                plannedWorkouts = plannedWorkouts(),
                change = change(thisWeek),
                records = records(),
                consistency = consistency(),
                blockProgress = blockProgress(),
                strengthTrends = strengthTrends(),
                weeklySets = weeklySets(),
            )
    }

    private fun plannedWorkouts(): Int? = plannedWorkoutsIn(weekStart)

    /** Routine days the active plan schedules in the week from [start]; null where it has none. */
    private fun plannedWorkoutsIn(start: LocalDate): Int? {
        if (schedule == null) return null
        return (0 until DAYS_IN_WEEK)
            .count { start.plusDays(it.toLong()).isRoutineDay() }
            .takeIf { it > 0 }
    }

    /**
     * Last week is cut at the same weekday as today, so that a Wednesday is compared with last
     * Wednesday rather than with a whole week. There is no change to report before the first
     * workout of the week, without a week of history before this one, or in a deload, where doing
     * less is the point.
     */
    private fun change(thisWeek: List<Workout>): WeekChange? {
        if (thisWeek.isEmpty() || today.isDeload()) return null
        if (workouts.none { it.date < weekStart }) return null
        val current = totalsOf(thisWeek)
        val previous =
            totalsOf(workoutsIn(weekStart.minusWeeks(1), today.minusWeeks(1).plusDays(1)))
        return WeekChange(
            volume = ratio(current.volume, previous.volume),
            reps = ratio(current.reps.toDouble(), previous.reps.toDouble()),
            workouts = current.workouts - previous.workouts,
            timeExercised =
                ratio(
                    current.timeExercised.inWholeSeconds.toDouble(),
                    previous.timeExercised.inWholeSeconds.toDouble(),
                ),
        )
    }

    /**
     * An exercise done for the first time sets no record: there has to be an earlier best to beat.
     * A heavier estimated one-rep max is reported over a heavier set when both happened.
     */
    private fun records(): List<PersonalRecord> {
        val before = HashMap<Long, Best>()
        val thisWeek = HashMap<Long, Best>()
        val names = HashMap<Long, Name>()
        workouts.forEach { workout ->
            val bests = if (workout.date >= weekStart) thisWeek else before
            workout.loadedExercises().forEach { exercise ->
                names[exercise.id] = exercise.name
                exercise.sets.forEach { set ->
                    set.best()?.let { bests.merge(exercise.id, it, Best::max) }
                }
            }
        }
        return thisWeek
            .mapNotNull { (id, best) ->
                val previous = before[id] ?: return@mapNotNull null
                val name = names.getValue(id)
                when {
                    best.oneRepMax > previous.oneRepMax + EPSILON ->
                        PersonalRecord(
                            exerciseID = id,
                            exerciseName = name,
                            kind = PersonalRecord.Kind.EstimatedOneRepMax,
                            value = best.oneRepMax,
                            gain = best.oneRepMax - previous.oneRepMax,
                            massUnit = massUnit,
                        )
                    best.weight > previous.weight + EPSILON ->
                        PersonalRecord(
                            exerciseID = id,
                            exerciseName = name,
                            kind = PersonalRecord.Kind.HeaviestWeight,
                            value = best.weight,
                            gain = best.weight - previous.weight,
                            massUnit = massUnit,
                        )
                    else -> null
                }
            }
            .sortedByDescending { it.gain / (it.value - it.gain) }
    }

    /** Absent when the grid it draws would be empty. */
    private fun consistency(): TrainingConsistency? {
        val start = weekStart.minusWeeks(CONSISTENCY_WEEKS - 1L)
        if (workouts.none { it.date >= start }) return null
        val setsByDay =
            workouts
                .filter { it.date >= start }
                .groupBy { it.date }
                .mapValues { (_, dayWorkouts) -> dayWorkouts.sumOf { it.completedSets() } }
        val busiestDay = setsByDay.values.maxOrNull() ?: 0
        val dayLevels =
            List(CONSISTENCY_WEEKS * DAYS_IN_WEEK) { index ->
                val date = start.plusDays(index.toLong())
                val sets = setsByDay[date]
                when {
                    date > today -> TrainingConsistency.FUTURE
                    sets == null -> 0
                    busiestDay == 0 -> 1
                    else ->
                        ceil(TrainingConsistency.MAX_LEVEL * sets.toDouble() / busiestDay)
                            .toInt()
                            .coerceIn(1, TrainingConsistency.MAX_LEVEL)
                }
            }

        // Each week is held to what the plan scheduled in it, so starting a plan does not
        // retroactively fail the weeks before it; a week the plan does not reach needs one workout.
        fun targetOf(weekIndex: Int) =
            plannedWorkoutsIn(weekStart.plusWeeks(weekIndex.toLong())) ?: 1
        val workoutsPerWeek = workouts.groupingBy { weekIndexOf(it.date) }.eachCount()
        fun isMet(weekIndex: Int) = (workoutsPerWeek[weekIndex] ?: 0) >= targetOf(weekIndex)

        var streak = if (isMet(0)) 1 else 0
        var weekIndex = -1
        while (weekIndex > -HISTORY_WEEKS && isMet(weekIndex)) {
            streak++
            weekIndex--
        }
        var bestStreak = 0
        var run = 0
        for (index in -(HISTORY_WEEKS - 1)..0) {
            run = if (isMet(index)) run + 1 else 0
            bestStreak = max(bestStreak, run)
        }

        return TrainingConsistency(
            startDate = start,
            weekCount = CONSISTENCY_WEEKS,
            dayLevels = dayLevels,
            currentStreak = streak,
            bestStreak = bestStreak,
            weeklyTarget = targetOf(0),
            isTargetFromPlan = plannedWorkoutsIn(weekStart) != null,
            workoutsThisWeek = workoutsPerWeek[0] ?: 0,
            workoutCount = workouts.count { it.date >= start },
        )
    }

    private fun blockProgress(): BlockProgress? {
        val (selection, plan) = activePlan ?: return null
        val schedule = schedule ?: return null
        val position = schedule.positionOf(today) ?: return null
        val routineDays = plan.items.count { it is Plan.Item.Routine }
        if (routineDays == 0) return null

        val mesocycle = selection.mesocycle
        val blockLength = mesocycle.length?.takeIf { it > 0 } ?: selection.cycleCount
        val blockFirstCycle = position.cycleIndex / blockLength * blockLength
        val cyclesInBlock = minOf(blockLength, selection.cycleCount - blockFirstCycle)
        val itemCount = plan.items.size
        val routineIDs = plan.routines.map { it.id }.toSet()
        val blockStart = selection.startDate.plusDays(blockFirstCycle.toLong() * itemCount)

        val completedPerCycle =
            List(cyclesInBlock) { cycle ->
                val cycleStart = blockStart.plusDays(cycle.toLong() * itemCount)
                planWorkoutCount(cycleStart, cycleStart.plusDays(itemCount.toLong()), routineIDs)
                    .coerceAtMost(routineDays)
            }
        val scheduledBeforeToday =
            generateSequence(blockStart) { it.plusDays(1) }
                .takeWhile { it < today }
                .count { it.isRoutineDay() }
        val completedBeforeToday = planWorkoutCount(blockStart, today, routineIDs)
        val lastCycle = blockFirstCycle + blockLength - 1

        return BlockProgress(
            planName = plan.name?.takeIf { it.isNotBlank() },
            cycleNumber = position.cycleIndex - blockFirstCycle + 1,
            cycleCount = cyclesInBlock,
            isWeekly = itemCount == DAYS_IN_WEEK,
            isDeload = mesocycle.isDeload(position.cycleIndex),
            deloadCycleNumber =
                blockLength.takeIf {
                    cyclesInBlock == blockLength && mesocycle.isDeload(lastCycle)
                },
            completedSessions = completedPerCycle.sum(),
            plannedSessions = routineDays * cyclesInBlock,
            missedSessions = (scheduledBeforeToday - completedBeforeToday).coerceAtLeast(0),
            cycleProgress = completedPerCycle.map { it.toFloat() / routineDays },
        )
    }

    /** The lifts trained in the most weeks, each needing [MIN_TREND_WEEKS] to show a trend. */
    private fun strengthTrends(): List<StrengthTrend> {
        val start = weekStart.minusWeeks(STRENGTH_WEEKS - 1L)
        val weeklyBests = HashMap<Long, MutableMap<Int, Double>>()
        val sessions = HashMap<Long, Int>()
        val names = HashMap<Long, Name>()
        workouts
            .filter { it.date >= start }
            .forEach { workout ->
                val weekIndex = weekIndexOf(workout.date)
                workout.loadedExercises().forEach { exercise ->
                    val best =
                        exercise.sets.mapNotNull { it.best() }.maxOfOrNull { it.oneRepMax }
                            ?: return@forEach
                    names[exercise.id] = exercise.name
                    sessions.merge(exercise.id, 1, Int::plus)
                    weeklyBests.getOrPut(exercise.id) { HashMap() }.merge(weekIndex, best, ::maxOf)
                }
            }
        return weeklyBests.entries
            .filter { it.value.size >= MIN_TREND_WEEKS }
            .sortedWith(
                compareByDescending<Map.Entry<Long, Map<Int, Double>>> { it.value.size }
                    .thenByDescending { sessions.getValue(it.key) }
            )
            .take(STRENGTH_TREND_COUNT)
            .map { (id, bests) ->
                val values = bests.toSortedMap().values.toList()
                StrengthTrend(
                    exerciseID = id,
                    exerciseName = names.getValue(id),
                    values = values,
                    change = (values.last() - values.first()) / values.first(),
                    massUnit = massUnit,
                )
            }
    }

    private fun weeklySets(): List<WeekSets> {
        val weeks =
            List(SETS_WEEKS) { index ->
                val start = weekStart.minusWeeks(SETS_WEEKS - 1L - index)
                WeekSets(
                    startDate = start,
                    sets =
                        workoutsIn(start, start.plusDays(DAYS_IN_WEEK.toLong())).sumOf {
                            it.completedSets()
                        },
                    // Plans need not start on the first day of the week, so the middle of it
                    // decides.
                    isDeload = start.plusDays(DAYS_IN_WEEK / 2L).isDeload(),
                    isCurrent = index == SETS_WEEKS - 1,
                )
            }
        return weeks.takeIf { list -> list.any { it.sets > 0 } }.orEmpty()
    }

    private fun totalsOf(workouts: List<Workout>): DashboardStatistics =
        workouts.fold(DashboardStatistics.empty(massUnit)) { statistics, workout ->
            statistics.add(workout)
        }

    private fun DashboardStatistics.add(workout: Workout): DashboardStatistics {
        var volume = this.volume
        var reps = this.reps

        workout.exercises.forEach { exercise ->
            exercise.sets
                .filter { set -> set.isCompleted }
                .forEach { set ->
                    val setReps = set.reps ?: return@forEach
                    reps += setReps

                    val weight = set.totalWeight
                    val weightUnit = set.weightUnit
                    if (weight != null && weightUnit != null) {
                        volume += convertMass(weightUnit, weight) * setReps
                    }
                }
        }

        return copy(
            volume = volume,
            reps = reps,
            workouts = workouts + 1,
            timeExercised = timeExercised + workout.duration(),
        )
    }

    private fun ExerciseSet.best(): Best? {
        if (!isCompleted) return null
        val reps = reps?.takeIf { it > 0 } ?: return null
        val weight = totalWeight?.takeIf { it > 0.0 } ?: return null
        val unit = weightUnit ?: return null
        val load = convertMass(unit, weight)
        val oneRepMax =
            rir?.let { OneRepMaxCalculator.estimatedOneRepMax(load, reps, it, massUnit) }
                ?: OneRepMaxCalculator.getOneRepMax(load, reps, massUnit)
        return Best(oneRepMax = oneRepMax, weight = load)
    }

    private fun workoutsIn(start: LocalDate, endExclusive: LocalDate): List<Workout> =
        workouts.filter {
            it.date >= start && it.date < endExclusive
        }

    private fun planWorkoutCount(start: LocalDate, endExclusive: LocalDate, routineIDs: Set<Long>) =
        workoutsIn(start, endExclusive).count { it.routineID in routineIDs }

    private fun weekIndexOf(date: LocalDate): Int =
        Math.floorDiv(ChronoUnit.DAYS.between(weekStart, date), DAYS_IN_WEEK.toLong()).toInt()

    private fun LocalDate.isRoutineDay(): Boolean {
        val plan = activePlan?.second ?: return false
        val position = schedule?.positionOf(this) ?: return false
        return plan.items[position.itemOrderIndex] is Plan.Item.Routine
    }

    private fun LocalDate.isDeload(): Boolean {
        val selection = activePlan?.first ?: return false
        val position = schedule?.positionOf(this) ?: return false
        return selection.mesocycle.isDeload(position.cycleIndex)
    }

    private data class Best(val oneRepMax: Double, val weight: Double) {
        fun max(other: Best) =
            Best(
                oneRepMax = maxOf(oneRepMax, other.oneRepMax),
                weight = maxOf(weight, other.weight),
            )
    }

    companion object {
        const val HISTORY_WEEKS = 52
        const val CONSISTENCY_WEEKS = 16
        const val STRENGTH_WEEKS = 12
        const val SETS_WEEKS = 8
        const val STRENGTH_TREND_COUNT = 3
        const val MIN_TREND_WEEKS = 3

        /** Below the precision anyone enters a weight in, so rounding noise is no record. */
        private const val EPSILON = 0.01

        private fun ratio(current: Double, previous: Double): Double? =
            if (previous > 0.0) (current - previous) / previous else null
    }
}

private val Workout.date: LocalDate
    get() = startDate.toLocalDate()

private fun Workout.completedSets(): Int = exercises.sumOf { it.completedSets }

private fun Workout.loadedExercises(): List<Workout.Exercise> = exercises.filter {
    it.exerciseType == ExerciseType.Weight || it.exerciseType == ExerciseType.Calisthenics
}

private fun Workout.duration(): Duration =
    endDate?.let { end -> JavaDuration.between(startDate, end).toMillis().milliseconds }
        ?: Duration.ZERO
