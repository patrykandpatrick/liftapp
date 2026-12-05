package com.patrykandpatrick.liftapp.domain.plan

import com.patrykandpatrick.liftapp.domain.datastore.Preference
import com.patrykandpatrick.liftapp.domain.di.PreferenceQualifier
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * The settings to configure a plan from: its own if it has any, and [PlanSettings.Default] if not.
 */
class GetPlanSettingsUseCase
@Inject
constructor(
    @param:PreferenceQualifier.PlanSettings
    private val planSettings: Preference<Map<Long, PlanSettings>>,
    @param:PreferenceQualifier.ActivePlan private val activePlan: Preference<ActivePlan?>,
) {
    suspend operator fun invoke(planID: Long): PlanSettings =
        planSettings.get().first()[planID] ?: fromActivePlan(planID) ?: PlanSettings.Default

    /** A plan started before its settings were stored still knows its length and deloads. */
    private suspend fun fromActivePlan(planID: Long): PlanSettings? =
        activePlan
            .get()
            .first()
            ?.takeIf { it.planID == planID }
            ?.let { active ->
                PlanSettings.Default.copy(
                    cycleCount = active.cycleCount,
                    deloadEveryCycles = active.deloadEveryCycles,
                )
            }
}
