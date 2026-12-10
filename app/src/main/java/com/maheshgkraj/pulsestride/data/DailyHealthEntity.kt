package com.maheshgkraj.pulsestride.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_health")
data class DailyHealthEntity(
    @PrimaryKey val date: String, // Format: yyyy-MM-dd
    val steps: Int = 0,
    val briskSeconds: Int = 0,     // Steps >= 100 SPM
    val cardioSeconds: Int = 0,    // Steps >= 120 SPM
    val postMealWalks: Int = 0,    // Completed 10+ min post-meal walks
    val distanceMeters: Float = 0f,
    val caloriesKcal: Float = 0f,
    val dailyGoal: Int = 8000
) {
    val activeMinutes: Int
        get() = (briskSeconds + cardioSeconds) / 60
}
