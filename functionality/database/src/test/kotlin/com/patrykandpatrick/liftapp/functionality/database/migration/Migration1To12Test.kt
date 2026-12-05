package com.patrykandpatrick.liftapp.functionality.database.migration

import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.patrykandpatrick.liftapp.domain.di.DomainModule
import com.patrykandpatrick.liftapp.functionality.database.Database
import com.patrykandpatrick.liftapp.functionality.database.di.DatabaseModule
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Replays a version 1 database of the early development shape — flat `exercise_with_routine` and
 * `workout_with_exercise` rows — through every migration up to the current version. The schema is
 * the one found on a development device; no exported JSON describes it, since the committed
 * `1.json` is the later shape.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Migration1To12Test {

    @get:Rule
    val helper =
        MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), Database::class.java)

    private val json =
        DomainModule.provideJson(setOf(DatabaseModule.provideExerciseStringResourceSerializer()))

    private fun createEarlyDatabase() {
        val path =
            InstrumentationRegistry.getInstrumentation().targetContext.getDatabasePath(DB_NAME)
        path.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(path, null)
        val schema =
            checkNotNull(javaClass.getResourceAsStream("/early-v1-schema.sql")).reader().use {
                it.readText()
            }
        schema.split(";\n").filter { it.isNotBlank() }.forEach(db::execSQL)
        EXERCISE_IDS.forEach { id ->
            db.execSQL(
                "INSERT INTO exercise VALUES ($id, 'e$id', 'Weight', '[]', '[]', '[]', '{}')"
            )
        }
        db.execSQL("INSERT INTO routine VALUES (1, 'Push')")
        db.execSQL("INSERT INTO routine VALUES (2, 'Pull')")
        // Gapped and out-of-order on purpose: the order must survive and be renumbered.
        db.execSQL("INSERT INTO exercise_with_routine VALUES (1, 3, 5)")
        db.execSQL("INSERT INTO exercise_with_routine VALUES (1, 7, 0)")
        db.execSQL("INSERT INTO exercise_with_routine VALUES (1, 5, 2)")
        db.execSQL("INSERT INTO exercise_with_routine VALUES (2, 3, 0)")
        db.execSQL(
            "INSERT INTO workout VALUES (1, 1, 'Push', '2026-01-01T10:00', '2026-01-01T11:00', " +
                "'', NULL)"
        )
        db.execSQL("INSERT INTO workout_with_exercise VALUES (1, 7, 0)")
        db.execSQL("INSERT INTO workout_with_exercise VALUES (1, 3, 1)")
        db.execSQL(
            "INSERT INTO exercise_set VALUES (1, 1, 7, 50.0, 'kilogram', 8, NULL, NULL, NULL, " +
                "NULL, 0)"
        )
        db.execSQL("INSERT INTO plan VALUES (1, 'Plan', '', 1)")
        db.execSQL("PRAGMA user_version = 1")
        db.close()
    }

    private fun migrate(): SupportSQLiteDatabase {
        createEarlyDatabase()
        return helper.runMigrationsAndValidate(
            DB_NAME,
            18,
            true,
            Migration1To12,
            Migration12To13,
            Migration13To14(json),
            Migration14To15(json),
            Migration15To16(json),
            Migration16To17(),
            Migration17To18(json),
        )
    }

    @Test
    fun `a routine keeps its exercises in their old order`() {
        val db = migrate()

        val exercises =
            db.longs(
                "SELECT e.exercise_id FROM routine_item i JOIN exercise_with_routine_item e " +
                    "ON e.routine_item_id = i.routine_item_id WHERE i.routine_item_routine_id = 1 " +
                    "ORDER BY i.routine_item_order_index"
            )

        assertEquals(listOf(7L, 5L, 3L), exercises)
    }

    @Test
    fun `items are numbered from zero without gaps`() {
        val db = migrate()

        val indexes =
            db.longs(
                "SELECT routine_item_order_index FROM routine_item WHERE " +
                    "routine_item_routine_id = 1 ORDER BY routine_item_order_index"
            )

        assertEquals(listOf(0L, 1L, 2L), indexes)
    }

    @Test
    fun `a logged workout keeps its exercises, order and sets`() {
        val db = migrate()

        val exercises =
            db.longs(
                "SELECT e.exercise_id FROM workout_item i JOIN exercise_with_workout_item e " +
                    "ON e.workout_item_id = i.workout_item_id ORDER BY i.workout_item_order_index"
            )

        assertEquals(listOf(7L, 3L), exercises)
        assertEquals(listOf(8L), db.longs("SELECT exercise_set_reps FROM exercise_set"))
        assertEquals(
            listOf(""),
            db.strings("SELECT exercise_set_notes FROM exercise_set"),
        )
    }

    @Test
    fun `the flat tables are gone`() {
        val db = migrate()

        assertFalse(
            db.strings("SELECT name FROM sqlite_master WHERE type = 'table'").any {
                it == "exercise_with_routine" || it == "workout_with_exercise"
            }
        )
    }

    @Test
    fun `plans and exercises survive`() {
        val db = migrate()

        assertEquals(listOf("Plan"), db.strings("SELECT plan_name FROM `plan`"))
        assertEquals(EXERCISE_IDS.size.toLong(), db.longs("SELECT COUNT(*) FROM exercise").single())
    }

    private fun SupportSQLiteDatabase.longs(sql: String): List<Long> =
        query(sql).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getLong(0)) }
        }

    private fun SupportSQLiteDatabase.strings(sql: String): List<String> =
        query(sql).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }

    private companion object {
        const val DB_NAME = "early-v1-migration-test"
        val EXERCISE_IDS = listOf(3, 5, 7)
    }
}
