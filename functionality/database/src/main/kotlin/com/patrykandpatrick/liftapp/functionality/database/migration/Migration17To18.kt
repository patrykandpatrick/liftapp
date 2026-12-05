package com.patrykandpatrick.liftapp.functionality.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.patrykandpatrick.liftapp.domain.muscle.Muscle
import com.patrykandpatrick.liftapp.functionality.database.converter.MuscleListSerializer
import kotlinx.serialization.json.Json

/**
 * Re-tiers the muscles of built-in exercises, whose lists were authored for the body diagram and
 * overstated weekly volume. The schema is unchanged.
 *
 * A row is rewritten only while it still holds, tier for tier, lists the catalog once shipped, so a
 * user's own edit survives. The old and new lists are frozen here rather than read from
 * `DefaultExercises`, so a later change to the catalog cannot alter what this migration writes.
 *
 * **Running it twice is a no-op.**
 */
class Migration17To18(private val json: Json) : Migration(17, 18) {

    override fun migrate(db: SupportSQLiteDatabase) {
        RETIERS.forEach { retier ->
            val stored = db.tiersOf(retier.id) ?: return@forEach
            if (retier.from.none { it.matches(stored) }) return@forEach
            db.execSQL(
                "UPDATE `exercise` SET `exercise_main_muscles` = ?, " +
                    "`exercise_secondary_muscles` = ?, `exercise_tertiary_muscles` = ? " +
                    "WHERE `exercise_id` = ?",
                arrayOf<Any?>(
                    encode(retier.to.main),
                    encode(retier.to.secondary),
                    encode(retier.to.tertiary),
                    retier.id,
                ),
            )
        }
    }

    private fun SupportSQLiteDatabase.tiersOf(id: Long): Tiers? =
        query(
                "SELECT `exercise_main_muscles`, `exercise_secondary_muscles`, " +
                    "`exercise_tertiary_muscles` FROM `exercise` WHERE `exercise_id` = ?",
                arrayOf<Any?>(id),
            )
            .use { cursor ->
                if (cursor.moveToFirst()) {
                    Tiers(
                        decode(cursor.getString(0)),
                        decode(cursor.getString(1)),
                        decode(cursor.getString(2)),
                    )
                } else {
                    null
                }
            }

    private fun decode(value: String): List<Muscle> =
        json.decodeFromString(MuscleListSerializer, value)

    private fun encode(muscles: List<Muscle>): String =
        json.encodeToString(MuscleListSerializer, muscles)

    private class Tiers(
        val main: List<Muscle>,
        val secondary: List<Muscle>,
        val tertiary: List<Muscle>,
    ) {
        /** The editor does not preserve the order within a tier, so neither does the comparison. */
        fun matches(other: Tiers): Boolean =
            main.toSet() == other.main.toSet() &&
                secondary.toSet() == other.secondary.toSet() &&
                tertiary.toSet() == other.tertiary.toSet()
    }

    private class Retier(val id: Long, val from: List<Tiers>, val to: Tiers)

    private companion object {
        fun tiers(main: String, secondary: String, tertiary: String) =
            Tiers(muscles(main), muscles(secondary), muscles(tertiary))

        fun muscles(names: String): List<Muscle> =
            names.split(',').filter(String::isNotEmpty).map(Muscle::valueOf)

        val RETIERS =
            listOf(
                // PullUps
                Retier(
                    id = 2,
                    from =
                        listOf(
                            tiers("Lats", "Biceps,RearDelts,Forearms", "Abs"),
                            tiers("Lats,Biceps", "RearDelts,Forearms", "Abs"),
                        ),
                    to = tiers("Lats", "Biceps,RearDelts", "Abs,Forearms"),
                ),
                // FlatBenchPress
                Retier(
                    id = 6,
                    from = listOf(tiers("Chest,Triceps", "FrontDelts", "Forearms,Abs,Lats")),
                    to = tiers("Chest", "Triceps,FrontDelts", "Forearms,Abs,Lats"),
                ),
                // ChestExtension
                Retier(
                    id = 7,
                    from = listOf(tiers("Chest", "Biceps", "Forearms")),
                    to = tiers("Chest", "", "Forearms,Biceps"),
                ),
                // Deadlift
                Retier(
                    id = 8,
                    from =
                        listOf(
                            tiers(
                                "LowerBack,Glutes,Hamstrings",
                                "Forearms,Lats,Quadriceps,Traps",
                                "Abs",
                            )
                        ),
                    to =
                        tiers(
                            "LowerBack,Glutes,Hamstrings",
                            "Quadriceps",
                            "Abs,Forearms,Lats,Traps",
                        ),
                ),
                // LSit
                Retier(
                    id = 9,
                    from = listOf(tiers("Abs", "Forearms,Lats,Quadriceps", "FrontDelts,Biceps")),
                    to = tiers("Abs", "Quadriceps", "FrontDelts,Biceps,Forearms,Lats"),
                ),
                // Wipers
                Retier(
                    id = 10,
                    from = listOf(tiers("Abs", "Forearms,Lats,Quadriceps", "RearDelts,Biceps")),
                    to = tiers("Abs", "", "RearDelts,Biceps,Forearms,Lats,Quadriceps"),
                ),
                // LegRaise
                Retier(
                    id = 11,
                    from = listOf(tiers("Abs", "Forearms,Lats,Quadriceps", "RearDelts,Biceps")),
                    to = tiers("Abs", "", "RearDelts,Biceps,Forearms,Lats,Quadriceps"),
                ),
                // Squats
                Retier(
                    id = 13,
                    from = listOf(tiers("Quadriceps,Glutes", "LowerBack,Adductors", "Calves")),
                    to = tiers("Quadriceps,Glutes", "Adductors", "Calves,LowerBack"),
                ),
                // InclineBenchPress
                Retier(
                    id = 16,
                    from = listOf(tiers("Chest,Triceps", "FrontDelts", "Forearms,Abs,Lats")),
                    to = tiers("Chest", "Triceps,FrontDelts", "Forearms,Abs,Lats"),
                ),
                // DeclineBenchPress
                Retier(
                    id = 17,
                    from = listOf(tiers("Chest,Triceps", "FrontDelts", "Forearms,Abs,Lats")),
                    to = tiers("Chest", "Triceps,FrontDelts", "Forearms,Abs,Lats"),
                ),
                // FlatDbBenchPress
                Retier(
                    id = 18,
                    from = listOf(tiers("Chest,Triceps", "FrontDelts", "Forearms,Abs,Lats")),
                    to = tiers("Chest", "Triceps,FrontDelts", "Forearms,Abs,Lats"),
                ),
                // InclineDbBenchPress
                Retier(
                    id = 19,
                    from = listOf(tiers("Chest,Triceps", "FrontDelts", "Forearms,Abs,Lats")),
                    to = tiers("Chest", "Triceps,FrontDelts", "Forearms,Abs,Lats"),
                ),
                // DeclineDbBenchPress
                Retier(
                    id = 20,
                    from = listOf(tiers("Chest,Triceps", "FrontDelts", "Forearms,Abs,Lats")),
                    to = tiers("Chest", "Triceps,FrontDelts", "Forearms,Abs,Lats"),
                ),
                // HipThrust
                Retier(
                    id = 26,
                    from = listOf(tiers("Glutes", "Quadriceps,Hamstrings", "Abs,LowerBack")),
                    to = tiers("Glutes", "Hamstrings", "Abs,LowerBack,Quadriceps"),
                ),
                // Plank
                Retier(
                    id = 28,
                    from = listOf(tiers("Abs", "FrontDelts,Quadriceps", "")),
                    to = tiers("Abs", "", "FrontDelts,Quadriceps"),
                ),
                // AustralianPullUps
                Retier(
                    id = 29,
                    from = listOf(tiers("Lats", "Biceps,Forearms", "LowerBack")),
                    to = tiers("Lats", "Biceps,RearDelts", "LowerBack,Forearms"),
                ),
                // ChinUps
                Retier(
                    id = 30,
                    from =
                        listOf(
                            tiers("Lats", "Biceps,Forearms", "LowerBack"),
                            tiers("Lats,Biceps", "Forearms", "LowerBack"),
                        ),
                    to = tiers("Lats", "Biceps", "LowerBack,Forearms"),
                ),
                // BackExtension
                Retier(
                    id = 31,
                    from = listOf(tiers("LowerBack", "Lats,Glutes", "")),
                    to = tiers("LowerBack", "Glutes,Hamstrings", "Lats"),
                ),
                // DeclinePushUps
                Retier(
                    id = 32,
                    from = listOf(tiers("Chest,FrontDelts", "Triceps", "LowerBack,Lats,Glutes")),
                    to = tiers("Chest", "FrontDelts,Triceps", "LowerBack,Lats,Glutes"),
                ),
                // BarbellRows
                Retier(
                    id = 34,
                    from = listOf(tiers("Lats", "Traps,RearDelts", "Forearms")),
                    to = tiers("Lats", "Traps,RearDelts,Biceps", "Forearms"),
                ),
                // DumbbellRows
                Retier(
                    id = 35,
                    from = listOf(tiers("Lats", "Traps,RearDelts", "Forearms")),
                    to = tiers("Lats", "Traps,RearDelts,Biceps", "Forearms"),
                ),
                // ExplosiveKneeRaise
                Retier(
                    id = 39,
                    from = listOf(tiers("Abs", "Traps,RearDelts,Lats", "Forearms,Biceps")),
                    to = tiers("Abs", "", "Forearms,Biceps,Traps,RearDelts,Lats"),
                ),
                // PullUpHold
                Retier(
                    id = 43,
                    from = listOf(tiers("Lats", "Biceps,Traps", "Forearms")),
                    to = tiers("Lats", "Biceps", "Forearms,Traps"),
                ),
                // SeatedRows
                Retier(
                    id = 44,
                    from = listOf(tiers("Lats", "Traps,Biceps", "RearDelts,Forearms")),
                    to = tiers("Lats", "Traps,Biceps,RearDelts", "Forearms"),
                ),
                // HollowBody
                Retier(
                    id = 50,
                    from = listOf(tiers("Abs", "Quadriceps,FrontDelts", "")),
                    to = tiers("Abs", "", "FrontDelts,Quadriceps"),
                ),
                // GoodMornings
                Retier(
                    id = 59,
                    from = listOf(tiers("Hamstrings", "", "")),
                    to = tiers("Hamstrings", "Glutes", "LowerBack"),
                ),
                // HighKneeJumps
                Retier(
                    id = 60,
                    from = listOf(tiers("Hamstrings,Quadriceps,Calves", "Abs,LowerBack", "")),
                    to = tiers("Hamstrings,Quadriceps,Calves", "", "Abs,LowerBack"),
                ),
                // RomanianDeadlift
                Retier(
                    id = 65,
                    from =
                        listOf(
                            tiers(
                                "LowerBack,Glutes,Hamstrings",
                                "Forearms,Lats,Quadriceps,Traps",
                                "Abs",
                            )
                        ),
                    to =
                        tiers(
                            "LowerBack,Glutes,Hamstrings",
                            "",
                            "Abs,Forearms,Lats,Traps,Quadriceps",
                        ),
                ),
                // LowRow
                Retier(
                    id = 82,
                    from = listOf(tiers("Lats", "Biceps", "Forearms")),
                    to = tiers("Lats", "Biceps,RearDelts,Traps", "Forearms"),
                ),
                // PendelayRow
                Retier(
                    id = 83,
                    from = listOf(tiers("Lats,Traps", "Biceps", "Forearms")),
                    to = tiers("Lats,Traps", "Biceps,RearDelts", "Forearms"),
                ),
                // RackDeadlift
                Retier(
                    id = 84,
                    from =
                        listOf(
                            tiers(
                                "LowerBack,Glutes,Hamstrings",
                                "Forearms,Lats,Quadriceps,Traps",
                                "Abs",
                            )
                        ),
                    to =
                        tiers(
                            "LowerBack,Glutes,Hamstrings",
                            "Quadriceps",
                            "Abs,Forearms,Lats,Traps",
                        ),
                ),
                // TBarRow
                Retier(
                    id = 85,
                    from = listOf(tiers("Lats,Traps", "Biceps", "Forearms")),
                    to = tiers("Lats,Traps", "Biceps,RearDelts", "Forearms"),
                ),
                // ShotgunRow
                Retier(
                    id = 86,
                    from = listOf(tiers("Lats", "Biceps", "Forearms")),
                    to = tiers("Lats", "Biceps,RearDelts", "Forearms"),
                ),
                // ArnoldShoulderPress
                Retier(
                    id = 88,
                    from = listOf(tiers("FrontDelts", "Triceps", "Traps")),
                    to = tiers("FrontDelts", "Triceps,Traps", ""),
                ),
                // Snatch
                Retier(
                    id = 91,
                    from =
                        listOf(tiers("SideDelts", "LowerBack", "Forearms,Hamstrings,Glutes,Abs")),
                    to =
                        tiers(
                            "SideDelts",
                            "Quadriceps,Glutes,Hamstrings,Traps",
                            "Forearms,Abs,LowerBack",
                        ),
                ),
                // WallHandstand
                Retier(
                    id = 92,
                    from =
                        listOf(tiers("SideDelts", "LowerBack", "Forearms,Hamstrings,Glutes,Abs")),
                    to =
                        tiers(
                            "SideDelts",
                            "Traps,Triceps",
                            "Forearms,Hamstrings,Glutes,Abs,LowerBack",
                        ),
                ),
                // SuperMan
                Retier(
                    id = 95,
                    from = listOf(tiers("LowerBack", "RearDelts,Hamstrings", "")),
                    to = tiers("LowerBack", "Hamstrings,Glutes", "RearDelts"),
                ),
                // HighPull
                Retier(
                    id = 96,
                    from = listOf(tiers("SideDelts", "Glutes", "")),
                    to = tiers("SideDelts", "Glutes,Traps,Hamstrings", ""),
                ),
                // PowerClean
                Retier(
                    id = 98,
                    from =
                        listOf(tiers("FrontDelts", "Chest,Triceps,Quadriceps,Glutes", "Forearms")),
                    to =
                        tiers(
                            "FrontDelts",
                            "Quadriceps,Glutes,Traps,Hamstrings",
                            "Forearms,Triceps,Chest",
                        ),
                ),
                // IsometricWipers
                Retier(
                    id = 99,
                    from = listOf(tiers("Chest,FrontDelts", "Triceps", "LowerBack,Lats,Glutes")),
                    to = tiers("Chest", "FrontDelts,Triceps", "LowerBack,Lats,Glutes"),
                ),
                // ReverseGripBenchPress
                Retier(
                    id = 100,
                    from = listOf(tiers("Chest,Triceps", "FrontDelts", "Forearms,Abs,Lats")),
                    to = tiers("Chest", "Triceps,FrontDelts", "Forearms,Abs,Lats"),
                ),
            )
    }
}
