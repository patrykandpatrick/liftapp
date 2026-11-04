package com.patrykandpatrick.liftapp.functionality.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.patrykandpatrick.liftapp.functionality.database.exercise.DefaultExercises

/**
 * Gives `exercise` a fatigue cost, null for the rows that follow their role and set on the built-in
 * rows whose role gets it wrong, replayed from [DefaultExercises] by ID.
 *
 * Null rather than a stored default, because the cost an exercise takes from its role should move
 * when its role does. Rows the user created stay null for the same reason, and no user can have set
 * one before the column existed, so the replay overwrites nothing of theirs.
 *
 * **Every statement is idempotent**, so a second run is a no-op.
 */
class Migration16To17 : Migration(16, 17) {

    override fun migrate(db: SupportSQLiteDatabase) {
        if (FATIGUE_COST !in db.columnNames("exercise")) {
            db.execSQL("ALTER TABLE `exercise` ADD COLUMN `$FATIGUE_COST` TEXT")
        }
        DefaultExercises.exercises.forEachIndexed { index, exercise ->
            val fatigueCost = exercise.fatigueCost ?: return@forEachIndexed
            db.execSQL(
                "UPDATE `exercise` SET `$FATIGUE_COST` = ? WHERE `exercise_id` = ?",
                arrayOf<Any?>(fatigueCost.name, index + 1L),
            )
        }
    }

    private fun SupportSQLiteDatabase.columnNames(table: String): Set<String> =
        query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            buildSet { while (cursor.moveToNext()) add(cursor.getString(nameIndex)) }
        }

    private companion object {
        const val FATIGUE_COST = "exercise_fatigue_cost"
    }
}
