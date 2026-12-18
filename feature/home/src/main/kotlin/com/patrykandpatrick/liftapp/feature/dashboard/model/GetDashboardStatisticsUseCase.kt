package com.patrykandpatrick.liftapp.feature.dashboard.model

import com.patrykandpatrick.liftapp.domain.date.DAYS_IN_WEEK
import com.patrykandpatrick.liftapp.domain.date.GetFirstDayOfWeekUseCase
import com.patrykandpatrick.liftapp.domain.date.invoke
import com.patrykandpatrick.liftapp.domain.date.startOfWeek
import com.patrykandpatrick.liftapp.domain.plan.ActivePlan
import com.patrykandpatrick.liftapp.domain.plan.Plan
import com.patrykandpatrick.liftapp.domain.unit.GetPreferredMassUnitUseCase
import com.patrykandpatrick.liftapp.domain.unit.UnitConverter
import com.patrykandpatrick.liftapp.domain.unit.invoke
import com.patrykandpatrick.liftapp.domain.workout.GetPastWorkoutsInRangeContract
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * Reports on the week the dashboard is showing, which is the same week the day picker lays out, and
 * on the history behind it — see [DashboardHistory]. Sets that were never completed are left out,
 * so a workout that was abandoned partway only counts what was actually done.
 *
 * Volume per muscle is its own query: it reads the rolling seven days rather than the calendar week
 * these totals cover — see `GetMuscleVolumeUseCase`.
 */
class GetDashboardStatisticsUseCase
@Inject
constructor(
    private val getPastWorkouts: GetPastWorkoutsInRangeContract,
    private val getPreferredMassUnit: GetPreferredMassUnitUseCase,
    private val getFirstDayOfWeek: GetFirstDayOfWeekUseCase,
    private val unitConverter: UnitConverter,
) {
    operator fun invoke(
        today: LocalDate = LocalDate.now(),
        activePlan: Pair<ActivePlan, Plan>? = null,
    ): Flow<DashboardStatistics> =
        combine(getPreferredMassUnit(), getFirstDayOfWeek(), ::Pair).flatMapLatest {
            (massUnit, firstDayOfWeek) ->
            val weekStart = today.startOfWeek(firstDayOfWeek)
            val historyStart = weekStart.minusWeeks(DashboardHistory.HISTORY_WEEKS - 1L)
            getPastWorkouts
                .getPastWorkouts(
                    historyStart.atStartOfDay(),
                    weekStart.plusDays(DAYS_IN_WEEK.toLong()).atStartOfDay(),
                )
                .map { workouts ->
                    DashboardHistory(
                            workouts = workouts,
                            today = today,
                            weekStart = weekStart,
                            massUnit = massUnit,
                            convertMass = { from, value ->
                                unitConverter.convert(from, massUnit, value)
                            },
                            activePlan = activePlan,
                        )
                        .statistics()
                }
                .flowOn(Dispatchers.Default)
        }
}
