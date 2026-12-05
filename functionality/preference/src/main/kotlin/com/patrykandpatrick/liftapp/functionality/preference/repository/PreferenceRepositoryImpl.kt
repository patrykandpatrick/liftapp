package com.patrykandpatrick.liftapp.functionality.preference.repository

import android.app.Application
import android.text.format.DateFormat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.patrykandpatrick.liftapp.domain.datastore.Preference
import com.patrykandpatrick.liftapp.domain.date.GetFirstDayOfWeekUseCase
import com.patrykandpatrick.liftapp.domain.date.HourFormat
import com.patrykandpatrick.liftapp.domain.date.getDefaultFirstDayOfWeek
import com.patrykandpatrick.liftapp.domain.di.DefaultDispatcher
import com.patrykandpatrick.liftapp.domain.model.AllPreferences
import com.patrykandpatrick.liftapp.domain.plan.ActivePlan
import com.patrykandpatrick.liftapp.domain.plan.PlanSettings
import com.patrykandpatrick.liftapp.domain.preference.PreferenceRepository
import com.patrykandpatrick.liftapp.domain.theme.Theme
import com.patrykandpatrick.liftapp.domain.unit.GetPreferredMassUnitUseCase
import com.patrykandpatrick.liftapp.domain.unit.LongDistanceUnit
import com.patrykandpatrick.liftapp.domain.unit.MassUnit
import com.patrykandpatrick.liftapp.domain.unit.MediumDistanceUnit
import com.patrykandpatrick.liftapp.domain.unit.ShortDistanceUnit
import com.patrykandpatrick.liftapp.functionality.preference.datastore.PreferenceImpl
import com.patrykandpatrick.liftapp.functionality.preference.datastore.PreferenceManager
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.json.Json

private const val KEY_MASS_UNIT = "mass_unit"
private const val KEY_DISTANCE_UNIT = "distance_unit"
private const val KEY_HOUR_FORMAT = "hour_format"
private const val KEY_FIRST_DAY_OF_WEEK = "first_day_of_week"
private const val KEY_THEME = "theme"
private const val KEY_GOAL_INFO_VISIBLE = "goal_info_visible"
private const val KEY_ACTIVE_PLAN_ID = "active_plan_id"
private const val KEY_PLAN_SETTINGS = "plan_settings"

@Singleton
class PreferenceRepositoryImpl
@Inject
constructor(
    override val dataStore: DataStore<Preferences>,
    private val application: Application,
    private val json: Json,
    @DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) : PreferenceRepository, PreferenceManager, GetPreferredMassUnitUseCase, GetFirstDayOfWeekUseCase {

    private val coroutineScope = CoroutineScope(dispatcher + SupervisorJob())
    override val massUnit = enumPreference(KEY_MASS_UNIT, MassUnit.Kilograms)

    override fun getPreferredMassUnit(): Flow<MassUnit> = massUnit.get()

    override val longDistanceUnit = enumPreference(KEY_DISTANCE_UNIT, LongDistanceUnit.Kilometer)

    override val mediumDistanceUnit: Flow<MediumDistanceUnit> =
        longDistanceUnit.get().map { longDistanceUnit ->
            longDistanceUnit.getCorrespondingMediumDistanceUnit()
        }

    override val shortDistanceUnit: Flow<ShortDistanceUnit> =
        longDistanceUnit.get().map { longDistanceUnit ->
            longDistanceUnit.getCorrespondingShortDistanceUnit()
        }

    override val hourFormat = enumPreference(KEY_HOUR_FORMAT, HourFormat.Auto)

    override val firstDayOfWeek = enumPreference(KEY_FIRST_DAY_OF_WEEK, getDefaultFirstDayOfWeek())

    override fun getFirstDayOfWeek(): Flow<DayOfWeek> = firstDayOfWeek.get()

    override val theme = enumPreference(KEY_THEME, Theme.FollowSystem)

    override val goalInfoVisible: Preference<Boolean> =
        preference(booleanPreferencesKey(KEY_GOAL_INFO_VISIBLE), true)

    override val activePlan: Preference<ActivePlan?> =
        preference(
            key = stringPreferencesKey(KEY_ACTIVE_PLAN_ID),
            defaultValue = null,
            serialize = { json.encodeToString(it) },
            deserialize = { json.decodeFromString(it) },
        )

    override val planSettings: Preference<Map<Long, PlanSettings>> =
        preference(
            key = stringPreferencesKey(KEY_PLAN_SETTINGS),
            defaultValue = emptyMap(),
            serialize = { json.encodeToString(it) },
            deserialize = { json.decodeFromString(it) },
        )

    override val is24H: StateFlow<Boolean> =
        hourFormat
            .get()
            .map { preferenceHourFormat ->
                when (preferenceHourFormat) {
                    HourFormat.Auto -> DateFormat.is24HourFormat(application)
                    HourFormat.H12 -> false
                    HourFormat.H24 -> true
                }
            }
            .stateIn(coroutineScope, SharingStarted.Eagerly, getDefaultIs24H())

    override val currentFirstDayOfWeek: StateFlow<DayOfWeek> =
        firstDayOfWeek
            .get()
            .stateIn(coroutineScope, SharingStarted.Eagerly, getDefaultFirstDayOfWeek())

    override val allPreferences =
        dataStore.data.map { preferences ->
            val longDistanceUnit = longDistanceUnit.get(preferences)

            AllPreferences(
                massUnit = massUnit.get(preferences),
                longDistanceUnit = longDistanceUnit,
                mediumDistanceUnit = longDistanceUnit.getCorrespondingMediumDistanceUnit(),
                shortDistanceUnit = longDistanceUnit.getCorrespondingShortDistanceUnit(),
                hourFormat = hourFormat.get(preferences),
                firstDayOfWeek = firstDayOfWeek.get(preferences),
                theme = theme.get(preferences),
            )
        }

    private fun getDefaultIs24H(): Boolean = DateFormat.is24HourFormat(application)
}

private inline fun <reified E : Enum<E>> PreferenceManager.enumPreference(
    key: String,
    defaultValue: E,
): PreferenceImpl<E, String> =
    preference(
        stringPreferencesKey(key),
        defaultValue = defaultValue,
        serialize = { it.toString() },
        deserialize = {
            E::class.java.getMethod("valueOf", String::class.java).invoke(null, it) as E
        },
    )
