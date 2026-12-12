package com.maheshgkraj.pulsestride.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.Locale

private val Context.celebrationStore by preferencesDataStore(name = "celebration_prefs")

data class HealthBadge(
    val id: String,
    val title: String,
    val requirementText: String,
    val unlocked: Boolean,
    val progressFraction: Float
)

data class StreakStatus(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val todayCompleted: Boolean = false,
    val stepsNeededToday: Int = 0,
    val nextMilestoneDays: Int = 7
)

data class CelebrationBannerState(
    val showDailyGoalBurst: Boolean = false,
    val weeklyTargetMet: Boolean = false,
    val weeklySteps: Int = 0,
    val weeklyGoal: Int = 50000
)

object StreakEngine {
    val streakMilestones = listOf(
        7 to "7-Day Streak",
        15 to "15-Day Streak",
        30 to "30-Day Streak",
        50 to "50-Day Streak",
        100 to "100-Day Streak"
    )

    fun evaluateStreak(history: List<DailyHealthEntity>, fallbackGoal: Int): StreakStatus {
        val byDate = history.associateBy { it.date }
        val today = LocalDate.now()
        val todayEntry = byDate[today.toString()]
        val todayGoal = (todayEntry?.dailyGoal ?: fallbackGoal).coerceAtLeast(1)
        val todaySteps = todayEntry?.steps ?: 0
        val todayCompleted = todaySteps >= todayGoal

        var currentStreak = 0
        var cursor = if (todayCompleted) today else today.minusDays(1)
        while (true) {
            val row = byDate[cursor.toString()] ?: break
            val goal = row.dailyGoal.coerceAtLeast(1)
            if (row.steps >= goal) {
                currentStreak++
                cursor = cursor.minusDays(1)
            } else {
                break
            }
        }

        val sortedDates = history
            .filter { it.steps >= it.dailyGoal.coerceAtLeast(1) }
            .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
            .distinct()
            .sorted()

        var longest = 0
        var run = 0
        var prev: LocalDate? = null
        for (date in sortedDates) {
            if (prev != null && prev.plusDays(1) == date) {
                run++
            } else {
                run = 1
            }
            if (run > longest) longest = run
            prev = date
        }

        val nextMilestone = streakMilestones.firstOrNull { it.first > currentStreak }?.first ?: 100
        val neededToday = (todayGoal - todaySteps).coerceAtLeast(0)

        return StreakStatus(
            currentStreak = currentStreak,
            longestStreak = maxOf(longest, currentStreak),
            todayCompleted = todayCompleted,
            stepsNeededToday = neededToday,
            nextMilestoneDays = nextMilestone
        )
    }

    fun evaluateStreakBadges(streak: StreakStatus): List<HealthBadge> {
        val best = streak.longestStreak
        return streakMilestones.map { (days, title) ->
            HealthBadge(
                id = "streak_$days",
                title = title,
                requirementText = "$days consecutive days",
                unlocked = best >= days,
                progressFraction = (best.toFloat() / days).coerceIn(0f, 1f)
            )
        }
    }
}

object BadgeEngine {
    private val stepMilestones = listOf(
        10_000 to "First 10K",
        50_000 to "Stride Starter",
        100_000 to "Century Walker",
        250_000 to "Quarter Million",
        500_000 to "Half Million",
        1_000_000 to "Million Step Club"
    )

    private val distanceKmMilestones = listOf(
        5f to "5 km Starter",
        10f to "10 km Trail",
        25f to "25 km Pacer",
        50f to "50 km Explorer",
        100f to "100 km Century",
        250f to "250 km Trekker",
        500f to "500 km Voyager",
        1000f to "1,000 km Grand Tour",
        5000f to "5,000 km Legend"
    )

    fun evaluateBadges(history: List<DailyHealthEntity>, fallbackGoal: Int = 8000): List<HealthBadge> {
        val streak = StreakEngine.evaluateStreak(history, fallbackGoal)
        val streakBadges = StreakEngine.evaluateStreakBadges(streak)

        val totalSteps = history.sumOf { it.steps }
        val totalKm = history.sumOf { it.distanceMeters.toDouble() }.toFloat() / 1000f

        val stepBadges = stepMilestones.map { (targetSteps, title) ->
            HealthBadge(
                id = "steps_$targetSteps",
                title = title,
                requirementText = String.format(Locale.US, "%,d steps", targetSteps),
                unlocked = totalSteps >= targetSteps,
                progressFraction = (totalSteps.toFloat() / targetSteps).coerceIn(0f, 1f)
            )
        }

        val distanceBadges = distanceKmMilestones.map { (targetKm, title) ->
            val reqLabel = if (targetKm >= 100f) {
                String.format(Locale.US, "%,.0f km", targetKm)
            } else {
                String.format(Locale.US, "%.0f km", targetKm)
            }
            HealthBadge(
                id = "km_${targetKm.toInt()}",
                title = title,
                requirementText = reqLabel,
                unlocked = totalKm >= targetKm,
                progressFraction = (totalKm / targetKm).coerceIn(0f, 1f)
            )
        }

        return streakBadges + stepBadges + distanceBadges
    }
}

class CelebrationStore(private val context: Context) {
    companion object {
        private val KEY_LAST_CELEBRATED_DAY = stringPreferencesKey("last_celebrated_day")
    }

    val lastCelebratedDayFlow: Flow<String> = context.celebrationStore.data.map { prefs ->
        prefs[KEY_LAST_CELEBRATED_DAY] ?: ""
    }

    suspend fun markTodayCelebrated() {
        val today = LocalDate.now().toString()
        context.celebrationStore.edit { prefs ->
            prefs[KEY_LAST_CELEBRATED_DAY] = today
        }
    }
}

