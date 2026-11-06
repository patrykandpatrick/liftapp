package com.patrykandpatrick.liftapp.functionality.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Development installs of the rewrite created their schema under version 1 before the version was
 * raised past the published app's 11, and version 1 held two different shapes over that time:
 * - **Early:** one flat `exercise_with_routine` and `workout_with_exercise` row per exercise, no
 *   `routine_item`, `superset` or `workout_item`, no `routine_order_index`, no
 *   `exercise_set_notes`. [upgradeEarlyShape] turns it into the version 12 shape.
 * - **Late:** already the version 12 shape, where only the schedule indexes were missing.
 *
 * (A version-1 database of the published app also lands here, but the published app itself had no
 * migration path from below 6, so those installs could not update in either app.)
 */
object Migration1To12 : Migration(1, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        if (db.hasTable("exercise_with_routine")) db.upgradeEarlyShape()
        db.createPlanItemScheduleIndexes()
    }

    /**
     * Every flat row becomes a single-exercise item: the early shape had no supersets, so each item
     * is of type `Exercise` and carries no sets or rest time of its own. Items are numbered from
     * zero by the old `order_index`, so the unique (container, order) index holds even where the
     * old values were gapped. The numbering is a correlated `COUNT` rather than a window function,
     * which SQLite only has from Android 11, and the app's minimum is 8.
     */
    private fun SupportSQLiteDatabase.upgradeEarlyShape() {
        execSQL("ALTER TABLE `routine` ADD COLUMN `routine_order_index` INTEGER NOT NULL DEFAULT 0")
        execSQL("UPDATE `routine` SET `routine_order_index` = `routine_id`")
        execSQL(
            "ALTER TABLE `exercise_set` ADD COLUMN `exercise_set_notes` TEXT NOT NULL DEFAULT ''"
        )

        NEW_TABLES.forEach(::execSQL)

        execSQL(
            "INSERT INTO `routine_item` (`routine_item_routine_id`, `routine_item_order_index`, " +
                "`routine_item_type`) SELECT r.`routine_id`, ${position("exercise_with_routine", "routine_id", "r")}, " +
                "'Exercise' FROM `exercise_with_routine` r"
        )
        execSQL(
            "INSERT INTO `exercise_with_routine_item` (`routine_item_id`, `exercise_id`, " +
                "`routine_item_exercise_order_index`) SELECT i.`routine_item_id`, r.`exercise_id`, 0 " +
                "FROM `exercise_with_routine` r JOIN `routine_item` i " +
                "ON i.`routine_item_routine_id` = r.`routine_id` " +
                "AND i.`routine_item_order_index` = ${position("exercise_with_routine", "routine_id", "r")}"
        )
        execSQL(
            "INSERT INTO `workout_item` (`workout_item_workout_id`, `workout_item_order_index`, " +
                "`workout_item_type`) SELECT w.`workout_id`, ${position("workout_with_exercise", "workout_id", "w")}, " +
                "'Exercise' FROM `workout_with_exercise` w"
        )
        execSQL(
            "INSERT INTO `exercise_with_workout_item` (`workout_item_id`, `exercise_id`, " +
                "`workout_item_exercise_order_index`, `workout_item_exercise_notes`) " +
                "SELECT i.`workout_item_id`, w.`exercise_id`, 0, '' " +
                "FROM `workout_with_exercise` w JOIN `workout_item` i " +
                "ON i.`workout_item_workout_id` = w.`workout_id` " +
                "AND i.`workout_item_order_index` = ${position("workout_with_exercise", "workout_id", "w")}"
        )

        execSQL("DROP VIEW IF EXISTS `routine_with_exercise_names`")
        execSQL(ROUTINE_WITH_EXERCISE_NAMES)
        execSQL("DROP TABLE `exercise_with_routine`")
        execSQL("DROP TABLE `workout_with_exercise`")
        rebuildPlanItem()
    }

    /** The zero-based place of row [alias] among the rows of [table] sharing its [container]. */
    private fun position(table: String, container: String, alias: String): String =
        "(SELECT COUNT(*) FROM `$table` o WHERE o.`$container` = $alias.`$container` AND " +
            "(o.`order_index` < $alias.`order_index` OR (o.`order_index` = $alias.`order_index` " +
            "AND o.`exercise_id` < $alias.`exercise_id`)))"

    /** The key moved from (plan, routine) to (plan, position), so a routine can recur in a plan. */
    private fun SupportSQLiteDatabase.rebuildPlanItem() {
        execSQL("ALTER TABLE `plan_item` RENAME TO `plan_item_early`")
        execSQL("DROP INDEX IF EXISTS `index_plan_item_plan_item_plan_id`")
        execSQL("DROP INDEX IF EXISTS `index_plan_item_plan_item_routine_id`")
        execSQL(
            "CREATE TABLE IF NOT EXISTS `plan_item` (`plan_item_plan_id` INTEGER NOT NULL, " +
                "`plan_item_routine_id` INTEGER NOT NULL, `plan_item_order_index` INTEGER NOT NULL, " +
                "PRIMARY KEY(`plan_item_plan_id`, `plan_item_order_index`), " +
                "FOREIGN KEY(`plan_item_plan_id`) REFERENCES `plan`(`plan_id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`plan_item_routine_id`) " +
                "REFERENCES `routine`(`routine_id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        execSQL(
            "INSERT OR IGNORE INTO `plan_item` SELECT `plan_item_plan_id`, " +
                "`plan_item_routine_id`, `plan_item_order_index` FROM `plan_item_early`"
        )
        execSQL("DROP TABLE `plan_item_early`")
        execSQL(
            "CREATE INDEX IF NOT EXISTS `index_plan_item_plan_item_plan_id` " +
                "ON `plan_item` (`plan_item_plan_id`)"
        )
        execSQL(
            "CREATE INDEX IF NOT EXISTS `index_plan_item_plan_item_routine_id` " +
                "ON `plan_item` (`plan_item_routine_id`)"
        )
    }

    private fun SupportSQLiteDatabase.hasTable(name: String): Boolean =
        query("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(name)).use {
            it.moveToFirst()
        }

    private const val ROUTINE_WITH_EXERCISE_NAMES =
        "CREATE VIEW `routine_with_exercise_names` AS SELECT routine_id, routine_name, " +
            "routine_order_index, COALESCE(GROUP_CONCAT(exercise_name, ', '), '') as " +
            "exercise_names FROM (SELECT routine.*, exercise.exercise_name, " +
            "item.routine_item_order_index, membership.routine_item_exercise_order_index " +
            "FROM routine LEFT JOIN routine_item item ON routine.routine_id = " +
            "item.routine_item_routine_id LEFT JOIN exercise_with_routine_item membership ON " +
            "membership.routine_item_id = item.routine_item_id LEFT JOIN exercise ON " +
            "exercise.exercise_id = membership.exercise_id ORDER BY item.routine_item_routine_id, " +
            "item.routine_item_order_index, membership.routine_item_exercise_order_index) " +
            "GROUP BY routine_id"

    private val NEW_TABLES =
        listOf(
            "CREATE TABLE IF NOT EXISTS `routine_item` (`routine_item_id` INTEGER PRIMARY KEY " +
                "AUTOINCREMENT NOT NULL, `routine_item_routine_id` INTEGER NOT NULL, " +
                "`routine_item_order_index` INTEGER NOT NULL, `routine_item_type` TEXT NOT NULL, " +
                "FOREIGN KEY(`routine_item_routine_id`) REFERENCES `routine`(`routine_id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_routine_item_routine_item_routine_id` " +
                "ON `routine_item` (`routine_item_routine_id`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS " +
                "`index_routine_item_routine_item_routine_id_routine_item_order_index` " +
                "ON `routine_item` (`routine_item_routine_id`, `routine_item_order_index`)",
            "CREATE TABLE IF NOT EXISTS `exercise_with_routine_item` (`routine_item_id` " +
                "INTEGER NOT NULL, `exercise_id` INTEGER NOT NULL, " +
                "`routine_item_exercise_order_index` INTEGER NOT NULL, " +
                "PRIMARY KEY(`routine_item_id`, `exercise_id`), " +
                "FOREIGN KEY(`routine_item_id`) REFERENCES `routine_item`(`routine_item_id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`exercise_id`) " +
                "REFERENCES `exercise`(`exercise_id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_exercise_with_routine_item_exercise_id` " +
                "ON `exercise_with_routine_item` (`exercise_id`)",
            "CREATE TABLE IF NOT EXISTS `superset` (`superset_routine_item_id` INTEGER NOT NULL, " +
                "`superset_sets` INTEGER NOT NULL, `superset_rest_time_millis` INTEGER NOT NULL, " +
                "PRIMARY KEY(`superset_routine_item_id`), FOREIGN KEY(`superset_routine_item_id`) " +
                "REFERENCES `routine_item`(`routine_item_id`) ON UPDATE NO ACTION " +
                "ON DELETE CASCADE )",
            "CREATE TABLE IF NOT EXISTS `workout_item` (`workout_item_id` INTEGER PRIMARY KEY " +
                "AUTOINCREMENT NOT NULL, `workout_item_workout_id` INTEGER NOT NULL, " +
                "`workout_item_order_index` INTEGER NOT NULL, `workout_item_type` TEXT NOT NULL, " +
                "`workout_item_sets` INTEGER, `workout_item_rest_time_millis` INTEGER, " +
                "FOREIGN KEY(`workout_item_workout_id`) REFERENCES `workout`(`workout_id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_workout_item_workout_item_workout_id` " +
                "ON `workout_item` (`workout_item_workout_id`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS " +
                "`index_workout_item_workout_item_workout_id_workout_item_order_index` " +
                "ON `workout_item` (`workout_item_workout_id`, `workout_item_order_index`)",
            "CREATE TABLE IF NOT EXISTS `exercise_with_workout_item` (`workout_item_id` " +
                "INTEGER NOT NULL, `exercise_id` INTEGER NOT NULL, " +
                "`workout_item_exercise_order_index` INTEGER NOT NULL, " +
                "`workout_item_exercise_notes` TEXT NOT NULL, " +
                "PRIMARY KEY(`workout_item_id`, `exercise_id`), " +
                "FOREIGN KEY(`workout_item_id`) REFERENCES `workout_item`(`workout_item_id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`exercise_id`) " +
                "REFERENCES `exercise`(`exercise_id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_exercise_with_workout_item_exercise_id` " +
                "ON `exercise_with_workout_item` (`exercise_id`)",
        )
}

internal fun SupportSQLiteDatabase.createPlanItemScheduleIndexes() {
    execSQL(
        "CREATE INDEX IF NOT EXISTS `index_plan_item_schedule_plan_id` " +
            "ON `plan_item_schedule` (`plan_item_schedule_plan_id`)"
    )
    execSQL(
        "CREATE INDEX IF NOT EXISTS `index_plan_item_routine_id` " +
            "ON `plan_item_schedule` (`plan_item_routine_id`)"
    )
}
