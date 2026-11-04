package com.patrykandpatrick.liftapp.functionality.database.migration

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.patrykandpatrick.liftapp.domain.exercise.FatigueCost
import com.patrykandpatrick.liftapp.domain.model.Name
import com.patrykandpatrick.liftapp.functionality.database.Database
import com.patrykandpatrick.liftapp.functionality.database.exercise.DefaultExercises
import com.patrykandpatrick.liftapp.functionality.database.string.ExerciseStringResource
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Replays a version 16 database through [Migration16To17], which adds the fatigue cost and writes
 * the built-in exceptions onto their rows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Migration16To17Test {

    @get:Rule
    val helper =
        MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), Database::class.java)

    private val migration = Migration16To17()

    private fun migrate(): SupportSQLiteDatabase {
        helper.createDatabase(DB_NAME, 16).apply {
            listOf(GOOD_MORNINGS_ID, CURL_ID, USER_EXERCISE_ID).forEach { insertExercise(it) }
            close()
        }
        return helper.runMigrationsAndValidate(DB_NAME, 17, true, migration)
    }

    @Test
    fun `a built-in exception gets the cost it was authored with`() {
        val db = migrate()

        assertEquals(FatigueCost.High.name, db.fatigueCostOf(GOOD_MORNINGS_ID))
    }

    @Test
    fun `a built-in exercise that follows its role is left to follow it`() {
        val db = migrate()

        assertNull(db.fatigueCostOf(CURL_ID))
    }

    @Test
    fun `an exercise the user created is left to follow its role`() {
        val db = migrate()

        assertNull(db.fatigueCostOf(USER_EXERCISE_ID))
    }

    @Test
    fun `running the migration twice changes nothing`() {
        val db = migrate()
        val afterFirstRun = listOf(GOOD_MORNINGS_ID, CURL_ID).map { db.fatigueCostOf(it) }

        migration.migrate(db)

        assertEquals(afterFirstRun, listOf(GOOD_MORNINGS_ID, CURL_ID).map { db.fatigueCostOf(it) })
    }

    private fun SupportSQLiteDatabase.insertExercise(id: Long) {
        execSQL(
            "INSERT INTO exercise (exercise_id, exercise_name, exercise_type, " +
                "exercise_main_muscles, exercise_secondary_muscles, exercise_tertiary_muscles, " +
                "exercise_progression_policy) " +
                "VALUES (?, '\"Exercise\"', 'Weight', '[]', '[]', '[]', 'DoubleProgression')",
            arrayOf<Any?>(id),
        )
    }

    private fun SupportSQLiteDatabase.fatigueCostOf(id: Long): String? =
        query("SELECT exercise_fatigue_cost FROM exercise WHERE exercise_id = ?", arrayOf(id))
            .use { cursor ->
                cursor.moveToFirst()
                cursor.getString(0)
            }

    private companion object {
        const val DB_NAME = "migration-16-17-test"
        const val USER_EXERCISE_ID = 500L

        /** Built-in rows hold IDs 1 through 101 in [DefaultExercises] order. */
        val GOOD_MORNINGS_ID = idOf(ExerciseStringResource.GoodMornings)
        val CURL_ID = idOf(ExerciseStringResource.DbBicepCurl)

        fun idOf(resource: ExerciseStringResource): Long =
            DefaultExercises.exercises.indexOfFirst { exercise ->
                (exercise.name as? Name.Resource)?.resource == resource
            } + 1L
    }
}
