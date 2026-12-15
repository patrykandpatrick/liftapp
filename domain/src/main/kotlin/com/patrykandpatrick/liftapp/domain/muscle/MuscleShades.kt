package com.patrykandpatrick.liftapp.domain.muscle

import kotlin.math.ceil

/**
 * How strongly to fill each muscle on a diagram, from 1, the faintest, to [LEVELS], full. A muscle
 * left out is not filled.
 *
 * Levels rather than exact strengths, because every distinct map is drawn and cached as an image of
 * its own: a handful of levels keeps that cache small and two routines alike look alike.
 */
@JvmInline
value class MuscleShades(val levels: Map<Muscle, Int>) {

    init {
        require(levels.values.all { it in 1..LEVELS }) { "A shade level must be in 1..$LEVELS." }
    }

    companion object {
        const val LEVELS = 4

        val Empty = MuscleShades(emptyMap())

        /** The muscle with the most sets is full; the rest scale down from it, never to nothing. */
        fun of(setsPerMuscle: Map<Muscle, Double>): MuscleShades {
            val max = setsPerMuscle.values.maxOrNull()?.takeIf { it > 0 } ?: return Empty
            return MuscleShades(
                setsPerMuscle
                    .filterValues { it > 0 }
                    .mapValues { (_, sets) ->
                        ceil(LEVELS * sets / max).toInt().coerceIn(1, LEVELS)
                    }
            )
        }
    }
}
