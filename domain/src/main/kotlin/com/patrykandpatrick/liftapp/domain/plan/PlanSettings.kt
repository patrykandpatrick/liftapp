package com.patrykandpatrick.liftapp.domain.plan

import com.patrykandpatrick.liftapp.domain.Constants
import com.patrykandpatrick.liftapp.domain.target.GenerationParameters
import com.patrykandpatrick.liftapp.domain.target.Mesocycle
import com.patrykandpatrick.liftapp.domain.target.TargetDefaults
import com.patrykandpatrick.liftapp.domain.target.TrainingIntent
import kotlinx.serialization.Serializable

/**
 * What a plan was last configured with, so the configurator can reopen on it.
 *
 * The properties have no defaults on purpose: every value is stored, and changing what a new plan
 * starts with leaves configured plans as they were. A property added later does need one, or the
 * settings already stored stop decoding.
 */
@Serializable
data class PlanSettings(
    val intent: TrainingIntent,
    val cycleCount: Int,
    val startingRir: Int,
    val baseSetCount: Int,
    val deloadEveryCycles: Int?,
    val setsAddedPerCycle: Int,
) {
    companion object {
        val Default =
            PlanSettings(
                intent = TrainingIntent.Both,
                cycleCount = Constants.TrainingPlan.DEFAULT_CYCLE_COUNT,
                startingRir = GenerationParameters.DEFAULT_STARTING_RIR,
                baseSetCount = TargetDefaults.SET_COUNT,
                deloadEveryCycles = Mesocycle.DEFAULT_LENGTH,
                setsAddedPerCycle = GenerationParameters.DEFAULT_SETS_ADDED_PER_CYCLE,
            )

        fun of(parameters: GenerationParameters) =
            PlanSettings(
                intent = parameters.intent,
                cycleCount = parameters.cycleCount,
                startingRir = parameters.startingRir,
                baseSetCount = parameters.baseSetCount,
                deloadEveryCycles = parameters.mesocycle.length,
                setsAddedPerCycle = parameters.setsAddedPerCycle,
            )
    }
}
