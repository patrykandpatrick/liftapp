package com.patrykandpatrick.liftapp.functionality.database.migration

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.patrykandpatrick.liftapp.domain.model.Name
import com.patrykandpatrick.liftapp.domain.muscle.Muscle
import com.patrykandpatrick.liftapp.functionality.database.Database
import com.patrykandpatrick.liftapp.functionality.database.converter.MuscleListSerializer
import com.patrykandpatrick.liftapp.functionality.database.exercise.DefaultExercises
import com.patrykandpatrick.liftapp.functionality.database.string.ExerciseStringResource
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Replays a version 17 database through [Migration17To18], which re-tiers built-in muscles. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Migration17To18Test {

    @get:Rule
    val helper =
        MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), Database::class.java)

    private val json = Json

    private val migration = Migration17To18(json)

    private fun migrate(vararg rows: Pair<Long, Tiers>): SupportSQLiteDatabase {
        helper.createDatabase(DB_NAME, 17).apply {
            rows.forEach { (id, tiers) -> insertExercise(id, tiers) }
            close()
        }
        return helper.runMigrationsAndValidate(DB_NAME, 18, true, migration)
    }

    @Test
    fun `a muscle that only holds the bar moves to the tertiary tier`() {
        val db = migrate(DEADLIFT_ID to OLD_DEADLIFT)

        assertEquals(seeded(DEADLIFT_ID), db.tiersOf(DEADLIFT_ID))
    }

    @Test
    fun `lists from an earlier development catalog are brought up to date too`() {
        val db =
            migrate(
                BENCH_ID to
                    Tiers(
                        main = listOf(Muscle.Chest, Muscle.Triceps),
                        secondary = listOf(Muscle.FrontDelts),
                        tertiary = listOf(Muscle.Forearms, Muscle.Abs, Muscle.Lats),
                    )
            )

        assertEquals(seeded(BENCH_ID), db.tiersOf(BENCH_ID))
    }

    @Test
    fun `the order within a tier does not make a row look edited`() {
        val reordered = OLD_DEADLIFT.copy(secondary = OLD_DEADLIFT.secondary.reversed())

        val db = migrate(DEADLIFT_ID to reordered)

        assertEquals(seeded(DEADLIFT_ID), db.tiersOf(DEADLIFT_ID))
    }

    @Test
    fun `a built-in exercise the user edited is left alone`() {
        val edited = OLD_DEADLIFT.copy(tertiary = emptyList())

        val db = migrate(DEADLIFT_ID to edited)

        assertEquals(edited, db.tiersOf(DEADLIFT_ID))
    }

    @Test
    fun `an exercise the user created is left alone`() {
        val db = migrate(USER_EXERCISE_ID to OLD_DEADLIFT)

        assertEquals(OLD_DEADLIFT, db.tiersOf(USER_EXERCISE_ID))
    }

    @Test
    fun `a catalog already up to date is unchanged, however often the migration runs`() {
        val ids = (1L..DefaultExercises.exercises.size).toList()
        val db = migrate(*ids.map { it to seeded(it) }.toTypedArray())

        migration.migrate(db)

        assertEquals(ids.map(::seeded), ids.map { db.tiersOf(it) })
    }

    private fun SupportSQLiteDatabase.insertExercise(id: Long, tiers: Tiers) {
        execSQL(
            "INSERT INTO exercise (exercise_id, exercise_name, exercise_type, " +
                "exercise_main_muscles, exercise_secondary_muscles, exercise_tertiary_muscles, " +
                "exercise_progression_policy) " +
                "VALUES (?, '\"Exercise\"', 'Weight', ?, ?, ?, 'DoubleProgression')",
            arrayOf<Any?>(id, encode(tiers.main), encode(tiers.secondary), encode(tiers.tertiary)),
        )
    }

    private fun SupportSQLiteDatabase.tiersOf(id: Long): Tiers =
        query(
                "SELECT exercise_main_muscles, exercise_secondary_muscles, " +
                    "exercise_tertiary_muscles FROM exercise WHERE exercise_id = ?",
                arrayOf<Any?>(id),
            )
            .use { cursor ->
                cursor.moveToFirst()
                Tiers(
                    decode(cursor.getString(0)),
                    decode(cursor.getString(1)),
                    decode(cursor.getString(2)),
                )
            }

    private fun encode(muscles: List<Muscle>): String =
        json.encodeToString(MuscleListSerializer, muscles)

    private fun decode(value: String): List<Muscle> =
        json.decodeFromString(MuscleListSerializer, value)

    private data class Tiers(
        val main: List<Muscle>,
        val secondary: List<Muscle>,
        val tertiary: List<Muscle>,
    )

    private companion object {
        const val DB_NAME = "migration-17-18-test"
        const val USER_EXERCISE_ID = 500L

        val DEADLIFT_ID = idOf(ExerciseStringResource.Deadlift)
        val BENCH_ID = idOf(ExerciseStringResource.FlatBenchPress)

        val OLD_DEADLIFT =
            Tiers(
                main = listOf(Muscle.LowerBack, Muscle.Glutes, Muscle.Hamstrings),
                secondary = listOf(Muscle.Forearms, Muscle.Lats, Muscle.Quadriceps, Muscle.Traps),
                tertiary = listOf(Muscle.Abs),
            )

        fun idOf(resource: ExerciseStringResource): Long =
            DefaultExercises.exercises.indexOfFirst { exercise ->
                (exercise.name as? Name.Resource)?.resource == resource
            } + 1L

        fun seeded(id: Long): Tiers =
            DefaultExercises.exercises[(id - 1).toInt()].let { exercise ->
                Tiers(exercise.mainMuscles, exercise.secondaryMuscles, exercise.tertiaryMuscles)
            }
    }
}
