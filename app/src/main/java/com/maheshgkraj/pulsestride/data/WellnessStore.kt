package com.maheshgkraj.pulsestride.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.wellnessStore by preferencesDataStore(name = "daily_wellness_prefs")

data class DailyWellnessState(
    val waterMl: Int = 0,
    val waterGoalMl: Int = 2500,
    val latestWeightKg: Float = 72.0f
)

class WellnessStore(private val context: Context) {
    companion object {
        private val KEY_WATER_DATE = stringPreferencesKey("water_date")
        private val KEY_WATER_ML = intPreferencesKey("water_ml")
        private val KEY_WATER_GOAL_ML = intPreferencesKey("water_goal_ml")
        private val KEY_LATEST_WEIGHT = floatPreferencesKey("latest_weight_kg")
    }

    val wellnessFlow: Flow<DailyWellnessState> = context.wellnessStore.data.map { prefs ->
        val today = LocalDate.now().toString()
        val savedDate = prefs[KEY_WATER_DATE] ?: ""
        val waterToday = if (savedDate == today) prefs[KEY_WATER_ML] ?: 0 else 0
        DailyWellnessState(
            waterMl = waterToday,
            waterGoalMl = prefs[KEY_WATER_GOAL_ML] ?: 2500,
            latestWeightKg = prefs[KEY_LATEST_WEIGHT] ?: 72.0f
        )
    }

    suspend fun addWater(deltaMl: Int) {
        val today = LocalDate.now().toString()
        context.wellnessStore.edit { prefs ->
            val savedDate = prefs[KEY_WATER_DATE] ?: ""
            val current = if (savedDate == today) prefs[KEY_WATER_ML] ?: 0 else 0
            prefs[KEY_WATER_DATE] = today
            prefs[KEY_WATER_ML] = (current + deltaMl).coerceIn(0, 10000)
        }
    }

    suspend fun setWeight(weightKg: Float) {
        context.wellnessStore.edit { prefs ->
            prefs[KEY_LATEST_WEIGHT] = weightKg.coerceIn(30f, 250f)
        }
    }
}
