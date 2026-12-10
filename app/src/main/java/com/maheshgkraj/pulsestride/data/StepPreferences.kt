package com.maheshgkraj.pulsestride.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "step_engine_prefs")

data class UserHealthProfile(
    val heightCm: Float = 170f,
    val weightKg: Float = 72f,
    val dailyStepGoal: Int = 8000
) {
    // Average walking stride length ~= height * 0.415
    val strideMeters: Float
        get() = (heightCm * 0.415f) / 100f
}

class StepPreferences(private val context: Context) {
    companion object {
        private val KEY_LAST_SENSOR_TOTAL = floatPreferencesKey("last_sensor_total")
        private val KEY_LAST_ACTIVE_DATE = stringPreferencesKey("last_active_date")
        private val KEY_LAST_STEP_TIMESTAMP = longPreferencesKey("last_step_timestamp")
        private val KEY_HEIGHT_CM = floatPreferencesKey("height_cm")
        private val KEY_WEIGHT_KG = floatPreferencesKey("weight_kg")
        private val KEY_DAILY_GOAL = intPreferencesKey("daily_goal")
    }

    suspend fun getLastSensorTotal(): Float =
        context.dataStore.data.first()[KEY_LAST_SENSOR_TOTAL] ?: -1f

    suspend fun setLastSensorTotal(value: Float) {
        context.dataStore.edit { it[KEY_LAST_SENSOR_TOTAL] = value }
    }

    suspend fun getLastActiveDate(): String =
        context.dataStore.data.first()[KEY_LAST_ACTIVE_DATE] ?: ""

    suspend fun setLastActiveDate(date: String) {
        context.dataStore.edit { it[KEY_LAST_ACTIVE_DATE] = date }
    }

    suspend fun getLastStepTimestamp(): Long =
        context.dataStore.data.first()[KEY_LAST_STEP_TIMESTAMP] ?: System.currentTimeMillis()

    suspend fun setLastStepTimestamp(timestamp: Long) {
        context.dataStore.edit { it[KEY_LAST_STEP_TIMESTAMP] = timestamp }
    }

    suspend fun getUserProfile(): UserHealthProfile {
        val prefs = context.dataStore.data.first()
        return UserHealthProfile(
            heightCm = prefs[KEY_HEIGHT_CM] ?: 170f,
            weightKg = prefs[KEY_WEIGHT_KG] ?: 72f,
            dailyStepGoal = prefs[KEY_DAILY_GOAL] ?: 8000
        )
    }

    suspend fun saveUserProfile(heightCm: Float, weightKg: Float, dailyGoal: Int) {
        context.dataStore.edit {
            it[KEY_HEIGHT_CM] = heightCm
            it[KEY_WEIGHT_KG] = weightKg
            it[KEY_DAILY_GOAL] = dailyGoal
        }
    }
}
