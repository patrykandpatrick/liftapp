package com.patrykandpatrick.liftapp.domain.exercise

/**
 * What one hard set of an exercise takes out of the lifter beyond the muscles it trains: the load
 * on the spine, the whole-body effort of a heavy free weight, the technique a tired lifter loses. A
 * set of deadlifts and a set of leg curls can credit the hamstrings alike and cost very differently
 * to recover from.
 *
 * It decides how a plan grows, never whether an exercise is allowed: a high-cost lift ramps more
 * slowly and keeps to lower reps, and a day that stacks too many of them is warned about.
 *
 * Constant names are the persisted format; renaming one is a silent data break.
 */
enum class FatigueCost {
    Low,
    Moderate,
    High;

    companion object {
        /**
         * [stated] where someone gave one, otherwise the cost [role] implies: the heavier a lift is
         * meant to be loaded, the more a set of it costs. Most exercises follow their role, which
         * is why only the exceptions are stored.
         */
        fun of(stated: FatigueCost?, role: ExerciseRole?): FatigueCost =
            stated
                ?: when (role) {
                    ExerciseRole.PrimaryCompound -> High
                    ExerciseRole.SecondaryCompound -> Moderate
                    ExerciseRole.Isolation,
                    null -> Low
                }
    }
}
