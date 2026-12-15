package com.patrykandpatrick.liftapp.domain.muscle

import com.patrykandpatrick.liftapp.domain.exercise.ExerciseType
import com.patrykandpatrick.liftapp.domain.routine.RoutineExerciseItem
import com.patrykandpatrick.liftapp.domain.target.TargetDefaults

/**
 * The working sets a routine gives each muscle, and the exercises they come from.
 *
 * Counted as a workout started from the routine outside any plan is prescribed: [setCount] sets of
 * every exercise, an exercise listed twice taken once. Credits and the exclusion of cardio follow
 * [MuscleVolume], so a figure here is the one the volume screens would credit for that workout.
 *
 * Counts keep their halves, unlike [MuscleVolume.wholeSetsOf]: within one routine a half is a
 * secondary muscle's share of named sets the lifter can see beside it, not a fraction of an
 * average.
 */
data class RoutineMuscleSets(
    /** Muscles with at least one credited set, the most sets first. */
    val worked: List<MuscleSets>,
    /** Muscles the routine only has steady the load, in [Muscle]'s order. */
    val steadied: List<MuscleSets>,
) {
    val maxSets: Double
        get() = worked.maxOfOrNull(MuscleSets::sets) ?: 0.0

    data class MuscleSets(val muscle: Muscle, val sources: List<Source>) {
        val sets: Double = sources.sumOf(Source::sets)
    }

    data class Source(val exerciseName: String, val tier: MuscleTier, val setCount: Int) {
        val sets: Double
            get() = setCount * tier.credit
    }

    companion object {
        fun of(
            exercises: List<RoutineExerciseItem>,
            setCount: Int = TargetDefaults.SET_COUNT,
        ): RoutineMuscleSets {
            val sourcesByMuscle = mutableMapOf<Muscle, MutableList<Source>>()
            exercises
                .distinctBy(RoutineExerciseItem::id)
                .filterNot { it.type == ExerciseType.Cardio }
                .forEach { exercise ->
                    exercise.tiers().forEach { (muscle, tier) ->
                        sourcesByMuscle
                            .getOrPut(muscle, ::mutableListOf)
                            .add(Source(exercise.name, tier, setCount))
                    }
                }

            val all = sourcesByMuscle.map { (muscle, sources) ->
                MuscleSets(muscle, sources.sortedBy { it.tier.credit == 0.0 })
            }
            val (worked, steadied) = all.partition { it.sets > 0 }
            return RoutineMuscleSets(
                worked =
                    worked.sortedWith(
                        compareByDescending(MuscleSets::sets).thenBy(MuscleSets::muscle)
                    ),
                steadied = steadied.sortedBy(MuscleSets::muscle),
            )
        }

        /** A muscle named in more than one tier keeps the highest, as in [MuscleVolume.of]. */
        private fun MuscleContainer.tiers(): Map<Muscle, MuscleTier> = buildMap {
            tertiaryMuscles.forEach { put(it, MuscleTier.Tertiary) }
            secondaryMuscles.forEach { put(it, MuscleTier.Secondary) }
            primaryMuscles.forEach { put(it, MuscleTier.Primary) }
        }
    }
}

/** What an exercise asks of a muscle, and the share of each set [MuscleVolume] credits for it. */
enum class MuscleTier(val credit: Double) {
    Primary(MuscleVolume.DIRECT),
    Secondary(MuscleVolume.INDIRECT),
    Tertiary(0.0),
}
