package com.patrykandpatrick.liftapp.domain.plan

import com.patrykandpatrick.liftapp.domain.target.TrainingIntent
import com.patrykandpatrick.liftapp.testing.TestPreferenceRepository
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class GetPlanSettingsUseCaseTest {

    private val preferences = TestPreferenceRepository()

    private val getPlanSettings =
        GetPlanSettingsUseCase(
            planSettings = preferences.planSettings,
            activePlan = preferences.activePlan,
        )

    @Test
    fun `A plan gets its own settings back, active or not`() = runTest {
        val settings = PlanSettings.Default.copy(intent = TrainingIntent.Strength, baseSetCount = 2)
        preferences.planSettings.set(mapOf(1L to settings))
        preferences.activePlan.set(activePlan(planID = 2L))

        assertEquals(settings, getPlanSettings(1L))
    }

    @Test
    fun `An active plan without stored settings keeps its length and deloads`() = runTest {
        preferences.activePlan.set(activePlan(planID = 1L))

        assertEquals(
            PlanSettings.Default.copy(cycleCount = 12, deloadEveryCycles = null),
            getPlanSettings(1L),
        )
    }

    @Test
    fun `A plan never configured gets the defaults`() = runTest {
        preferences.activePlan.set(activePlan(planID = 2L))

        assertEquals(PlanSettings.Default, getPlanSettings(1L))
    }

    private fun activePlan(planID: Long) =
        ActivePlan(planID = planID, startDate = LocalDate.of(2026, 9, 1), cycleCount = 12)
}
