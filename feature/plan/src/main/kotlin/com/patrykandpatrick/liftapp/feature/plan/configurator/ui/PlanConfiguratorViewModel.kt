package com.patrykandpatrick.liftapp.feature.plan.configurator.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patrykandpatrick.liftapp.core.model.toLoadableStateFlow
import com.patrykandpatrick.liftapp.core.text.TextFieldStateManager
import com.patrykandpatrick.liftapp.domain.model.Loadable
import com.patrykandpatrick.liftapp.domain.navigation.NavigationCommander
import com.patrykandpatrick.liftapp.domain.plan.GetPlanSettingsUseCase
import com.patrykandpatrick.liftapp.domain.plan.GetPlanUseCase
import com.patrykandpatrick.liftapp.domain.plan.Plan
import com.patrykandpatrick.liftapp.domain.plan.PlanSettings
import com.patrykandpatrick.liftapp.domain.plan.SetActivePlanUseCase
import com.patrykandpatrick.liftapp.domain.target.CheckPlanVolumeUseCase
import com.patrykandpatrick.liftapp.domain.target.GenerationParameters
import com.patrykandpatrick.liftapp.domain.target.Mesocycle
import com.patrykandpatrick.liftapp.domain.target.SetTarget
import com.patrykandpatrick.liftapp.domain.target.TrainingIntent
import com.patrykandpatrick.liftapp.domain.text.StringProvider
import com.patrykandpatrick.liftapp.domain.validation.validNumberHigherThanZero
import com.patrykandpatrick.liftapp.domain.workout.ExerciseSet
import com.patrykandpatrick.liftapp.feature.plan.configurator.model.Action
import com.patrykandpatrick.liftapp.navigation.data.PlanConfiguratorRouteData
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

@HiltViewModel
class PlanConfiguratorViewModel
@Inject
constructor(
    private val routeData: PlanConfiguratorRouteData,
    getPlanUseCase: GetPlanUseCase,
    private val getPlanSettings: GetPlanSettingsUseCase,
    private val savedStateHandle: SavedStateHandle,
    stringProvider: StringProvider,
    textFieldStateManager: TextFieldStateManager,
    private val navigationCommander: NavigationCommander,
    private val setActivePlanUseCase: SetActivePlanUseCase,
    private val checkPlanVolume: CheckPlanVolumeUseCase,
    coroutineScope: CoroutineScope,
) : ViewModel(coroutineScope) {
    private val dateFormat = DateTimeFormatter.ofPattern(stringProvider.dateWeekdayDayMonthYear)

    private val startDate =
        textFieldStateManager.localDateField(
            formatter = dateFormat,
            onValueChange = { refreshState() },
        )

    private val cycleCount =
        textFieldStateManager.intTextField(
            initialValue = PlanSettings.Default.cycleCount.toString(),
            validators = { validNumberHigherThanZero() },
            onValueChange = { refreshState() },
            veto = { it > MAX_CYCLE_COUNT },
        )

    private val startingRir =
        textFieldStateManager.intTextField(
            initialValue = PlanSettings.Default.startingRir.toString(),
            onValueChange = { refreshState() },
            veto = { it !in ExerciseSet.RIR_RANGE },
        )

    /** Zero is off: a plan short enough not to need a deload should not be given one. */
    private val deloadEveryCycles =
        textFieldStateManager.intTextField(
            initialValue = PlanSettings.Default.deloadEveryCycles.toString(),
            onValueChange = { refreshState() },
            veto = { it < 0 || it > MAX_CYCLE_COUNT },
        )

    private val baseSetCount =
        textFieldStateManager.intTextField(
            initialValue = PlanSettings.Default.baseSetCount.toString(),
            validators = { validNumberHigherThanZero() },
            onValueChange = { refreshState() },
            veto = { it < 0 || it > SetTarget.setRange.endInclusive },
        )

    private var setsAddedPerCycle =
        savedStateHandle[KEY_SETS_ADDED] ?: PlanSettings.Default.setsAddedPerCycle
        set(value) {
            field = value
            savedStateHandle[KEY_SETS_ADDED] = value
        }

    private var intent =
        savedStateHandle.get<String>(KEY_INTENT)?.let(TrainingIntent::valueOf)
            ?: PlanSettings.Default.intent
        set(value) {
            field = value
            savedStateHandle[KEY_INTENT] = value.name
        }

    private var rebuildTargets = false

    private val refreshState = MutableSharedFlow<Unit>(replay = 1)

    val screenState: StateFlow<Loadable<ScreenState>> = flow {
        restorePlanSettings()
        emitAll(
            getPlanUseCase.getPlan(routeData.planID).combine(refreshState.onStart { emit(Unit) }) {
                plan,
                _ ->
                getScreenState(plan)
            }
        )
    }
        .toLoadableStateFlow(viewModelScope)

    /**
     * Fills the form from the plan's own settings, once: after that the fields hold what the user
     * typed, which the saved state brings back by itself.
     */
    private suspend fun restorePlanSettings() {
        if (savedStateHandle.get<Boolean>(KEY_SETTINGS_RESTORED) == true) return
        val settings = getPlanSettings(routeData.planID)
        intent = settings.intent
        setsAddedPerCycle = settings.setsAddedPerCycle
        cycleCount.updateValue(settings.cycleCount)
        startingRir.updateValue(settings.startingRir)
        deloadEveryCycles.updateValue(settings.deloadEveryCycles ?: 0)
        baseSetCount.updateValue(settings.baseSetCount)
        savedStateHandle[KEY_SETTINGS_RESTORED] = true
    }

    private fun getScreenState(plan: Plan): ScreenState {
        val daysInCycle = plan.items.size * cycleCount.value
        return ScreenState(
            plan = plan,
            startDate = startDate,
            cycleCount = cycleCount,
            intent = intent,
            startingRir = startingRir,
            deloadEveryCycles = deloadEveryCycles,
            baseSetCount = baseSetCount,
            setsAddedPerCycle = setsAddedPerCycle,
            volumeCheck = checkPlanVolume(plan, parameters()),
            rebuildTargets = rebuildTargets,
            endDate = startDate.value.plusDays(daysInCycle.toLong()),
            lengthWeeks = daysInCycle / DayOfWeek.entries.size,
            lengthRemainingDays = daysInCycle % DayOfWeek.entries.size,
        )
    }

    private fun refreshState() {
        viewModelScope.launch { refreshState.emit(Unit) }
    }

    fun onAction(action: Action) {
        when (action) {
            Action.PopBackStack -> popBackStack()
            is Action.SetIntent -> selectIntent(action.intent)
            is Action.SetSetsAddedPerCycle -> {
                setsAddedPerCycle = action.sets
                refreshState()
            }
            is Action.SetRebuildTargets -> setRebuildTargets(action.rebuild)
            is Action.Save -> save(action.state.plan)
        }
    }

    private fun selectIntent(intent: TrainingIntent) {
        this.intent = intent
        refreshState()
    }

    private fun setRebuildTargets(rebuild: Boolean) {
        rebuildTargets = rebuild
        refreshState()
    }

    private fun popBackStack() {
        viewModelScope.launch { navigationCommander.popBackStack() }
    }

    private fun save(plan: Plan) {
        viewModelScope.launch {
            setActivePlanUseCase(
                plan = plan,
                startDate = startDate.value,
                parameters = parameters(),
                rebuildTargets = rebuildTargets,
            )
            navigationCommander.popBackStack()
        }
    }

    private fun parameters(): GenerationParameters =
        GenerationParameters(
            intent = intent,
            cycleCount = cycleCount.value.coerceAtLeast(1),
            startingRir = startingRir.value,
            baseSetCount = baseSetCount.value.coerceAtLeast(1),
            mesocycle = Mesocycle(deloadEveryCycles.value.takeIf { it > 0 }),
            setsAddedPerCycle = setsAddedPerCycle,
        )

    private companion object {
        const val MAX_CYCLE_COUNT = 999
        const val KEY_SETTINGS_RESTORED = "settings_restored"
        const val KEY_INTENT = "intent"
        const val KEY_SETS_ADDED = "sets_added_per_cycle"
    }
}
