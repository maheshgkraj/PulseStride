package com.maheshgkraj.pulsestride.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.maheshgkraj.pulsestride.data.DailyHealthEntity
import com.maheshgkraj.pulsestride.data.PulseStrideDatabase
import com.maheshgkraj.pulsestride.data.StepPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.ArrayDeque

enum class CadenceZone(val label: String) {
    IDLE("Resting"),
    CASUAL("Casual Stroll"),
    BRISK("Brisk Health Pace"),
    CARDIO("Power Cardio")
}

data class LiveMetrics(
    val currentSpm: Int = 0,
    val zone: CadenceZone = CadenceZone.IDLE,
    val sensorAvailable: Boolean = true
)

class StepSensorManager(context: Context) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val dao = PulseStrideDatabase.getInstance(appContext).healthDao()
    private val prefs = StepPreferences(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Sliding window of (timestampMs, cumulativeSteps) over the last 15 seconds for live SPM
    private val recentEvents = ArrayDeque<Pair<Long, Float>>()

    private val _liveMetrics = MutableStateFlow(
        LiveMetrics(sensorAvailable = stepSensor != null)
    )
    val liveMetrics: StateFlow<LiveMetrics> = _liveMetrics.asStateFlow()

    fun startListening() {
        stepSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    fun stopListening() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_STEP_COUNTER) return
        val totalSinceBoot = event.values.firstOrNull() ?: return
        val now = System.currentTimeMillis()

        val spm = calculateLiveSpm(now, totalSinceBoot)
        val zone = when {
            spm == 0 -> CadenceZone.IDLE
            spm < 100 -> CadenceZone.CASUAL
            spm < 120 -> CadenceZone.BRISK
            else -> CadenceZone.CARDIO
        }
        _liveMetrics.value = LiveMetrics(currentSpm = spm, zone = zone, sensorAvailable = true)

        scope.launch {
            processStepDelta(totalSinceBoot, spm, now)
        }
    }

    private fun calculateLiveSpm(nowMs: Long, currentTotal: Float): Int {
        recentEvents.addLast(nowMs to currentTotal)
        while (recentEvents.isNotEmpty() && nowMs - recentEvents.first.first > 15_000L) {
            recentEvents.removeFirst()
        }
        if (recentEvents.size < 2) return 0
        val oldest = recentEvents.first
        val elapsedSec = (nowMs - oldest.first) / 1000f
        if (elapsedSec < 3f) return 0
        val stepDiff = (currentTotal - oldest.second).coerceAtLeast(0f)
        return ((stepDiff / elapsedSec) * 60f).toInt().coerceIn(0, 220)
    }

    private suspend fun processStepDelta(totalSinceBoot: Float, spm: Int, nowMs: Long) {
        val today = LocalDate.now().toString()
        val lastDate = prefs.getLastActiveDate()
        val lastTotal = prefs.getLastSensorTotal()

        // First run initialization
        if (lastTotal < 0f) {
            prefs.setLastSensorTotal(totalSinceBoot)
            prefs.setLastActiveDate(today)
            prefs.setLastStepTimestamp(nowMs)
            ensureTodayRow(today)
            return
        }

        // Handle device reboot (sensor resets to 0)
        val deltaSteps = if (totalSinceBoot < lastTotal) {
            totalSinceBoot.toInt()
        } else {
            (totalSinceBoot - lastTotal).toInt()
        }

        prefs.setLastSensorTotal(totalSinceBoot)
        if (lastDate != today) {
            prefs.setLastActiveDate(today)
        }

        if (deltaSteps <= 0) return

        val lastStepTs = prefs.getLastStepTimestamp()
        prefs.setLastStepTimestamp(nowMs)

        val elapsedSec = ((nowMs - lastStepTs) / 1000L).toInt().coerceIn(1, 30)
        val profile = prefs.getUserProfile()
        val existing = ensureTodayRow(today)

        val deltaMeters = deltaSteps * profile.strideMeters
        // Calorie formula adjusted by cadence intensity (~0.04 kcal/step casual, ~0.055 brisk/cardio)
        val kcalPerStep = (profile.weightKg / 70f) * if (spm >= 100) 0.055f else 0.04f
        val deltaKcal = deltaSteps * kcalPerStep

        val addedBriskSec = if (spm in 100..119) elapsedSec else 0
        val addedCardioSec = if (spm >= 120) elapsedSec else 0

        dao.upsertDay(
            existing.copy(
                steps = existing.steps + deltaSteps,
                briskSeconds = existing.briskSeconds + addedBriskSec,
                cardioSeconds = existing.cardioSeconds + addedCardioSec,
                distanceMeters = existing.distanceMeters + deltaMeters,
                caloriesKcal = existing.caloriesKcal + deltaKcal,
                dailyGoal = profile.dailyStepGoal
            )
        )
    }

    private suspend fun ensureTodayRow(date: String): DailyHealthEntity {
        val existing = dao.getDay(date)
        if (existing != null) return existing
        val profile = prefs.getUserProfile()
        val fresh = DailyHealthEntity(date = date, dailyGoal = profile.dailyStepGoal)
        dao.upsertDay(fresh)
        return fresh
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
