package com.maheshgkraj.pulsestride.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import com.maheshgkraj.pulsestride.data.DailyHealthEntity
import com.maheshgkraj.pulsestride.data.PulseStrideDatabase
import com.maheshgkraj.pulsestride.data.StepPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

@OptIn(ExperimentalCoroutinesApi::class)
class StepSensorManager private constructor(context: Context) : SensorEventListener {

    companion object {
        private const val TAG = "StepSensorManager"
        private const val MAX_STEPS_PER_SEC = 4L
        private const val BURST_ALLOWANCE = 20L
        private const val IDLE_TIMEOUT_MS = 5_000L

        @Volatile
        private var INSTANCE: StepSensorManager? = null

        fun getInstance(context: Context): StepSensorManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: StepSensorManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val dao = PulseStrideDatabase.getInstance(appContext).healthDao()
    private val prefs = StepPreferences(appContext)

    // One event at a time, in arrival order
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val mutex = Mutex()

    private val recentEvents = ArrayDeque<Pair<Long, Float>>()
    private var idleJob: Job? = null

    @Volatile
    private var lastRawSensorValue: Float = -1f

    // false: keep the saved baseline after an app restart
    @Volatile
    private var needsBaselineAnchor: Boolean = false

    private var isRegistered = false

    private val _liveMetrics = MutableStateFlow(
        LiveMetrics(sensorAvailable = stepSensor != null)
    )
    val liveMetrics: StateFlow<LiveMetrics> = _liveMetrics.asStateFlow()

    @Synchronized
    fun startListening() {
        if (stepSensor == null) {
            Log.w(TAG, "TYPE_STEP_COUNTER is null on this device")
            return
        }
        if (isRegistered) return
        val ok = sensorManager.registerListener(this, stepSensor, SensorManager.SENSOR_DELAY_UI)
        isRegistered = ok
        Log.d(TAG, "Registered TYPE_STEP_COUNTER listener: $ok")
    }

    @Synchronized
    fun stopListening() {
        if (!isRegistered) return
        sensorManager.unregisterListener(this)
        isRegistered = false
        Log.d(TAG, "Unregistered TYPE_STEP_COUNTER listener")
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_STEP_COUNTER) return
        val totalSinceBoot = event.values.firstOrNull() ?: return
        val now = System.currentTimeMillis()
        lastRawSensorValue = totalSinceBoot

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

        // Show "Resting" when no new steps arrive
        idleJob?.cancel()
        idleJob = scope.launch {
            delay(IDLE_TIMEOUT_MS)
            _liveMetrics.value = LiveMetrics()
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
        mutex.withLock {
            val today = LocalDate.now().toString()
            val lastDate = prefs.getLastActiveDate()
            val storedTotal = prefs.getLastSensorTotal()

            // Anchor on first ever reading, after reset, or on a new day
            if (needsBaselineAnchor || storedTotal < 0f || lastDate != today) {
                prefs.setLastSensorTotal(totalSinceBoot)
                prefs.setLastActiveDate(today)
                prefs.setLastStepTimestamp(nowMs)
                needsBaselineAnchor = false
                ensureTodayRow(today)
                Log.d(TAG, "Anchored baseline=$totalSinceBoot date=$today")
                return
            }

            // A smaller value than before means the phone rebooted
            val rawDelta = if (totalSinceBoot < storedTotal) {
                totalSinceBoot.toInt()
            } else {
                (totalSinceBoot - storedTotal).toInt()
            }

            prefs.setLastSensorTotal(totalSinceBoot)
            prefs.setLastActiveDate(today)
            if (rawDelta <= 0) return

            // Limit by how many steps are possible in the time passed
            val lastStepTs = prefs.getLastStepTimestamp()
            val gapSec = ((nowMs - lastStepTs) / 1000L).coerceAtLeast(1L)
            val maxPossible = gapSec * MAX_STEPS_PER_SEC + BURST_ALLOWANCE
            val deltaSteps = rawDelta.toLong().coerceAtMost(maxPossible).toInt()
            prefs.setLastStepTimestamp(nowMs)

            val elapsedSec = gapSec.coerceAtMost(30L).toInt()
            val profile = prefs.getUserProfile()
            val existing = ensureTodayRow(today)

            val deltaMeters = deltaSteps * profile.strideMeters
            val kcalPerStep = (profile.weightKg / 70f) * if (spm >= 100) 0.055f else 0.04f
            val deltaKcal = deltaSteps * kcalPerStep

            val addedBriskSec = if (spm in 100..119) elapsedSec else 0
            val addedCardioSec = if (spm >= 120) elapsedSec else 0

            val updatedSteps = existing.steps + deltaSteps
            dao.upsertDay(
                existing.copy(
                    steps = updatedSteps,
                    briskSeconds = existing.briskSeconds + addedBriskSec,
                    cardioSeconds = existing.cardioSeconds + addedCardioSec,
                    distanceMeters = existing.distanceMeters + deltaMeters,
                    caloriesKcal = existing.caloriesKcal + deltaKcal,
                    dailyGoal = profile.dailyStepGoal
                )
            )
            Log.d(TAG, "Saved +$deltaSteps (raw=$rawDelta, sensor=$totalSinceBoot) today=$updatedSteps")
        }
    }

    suspend fun addTestSteps(count: Int = 100) {
        mutex.withLock {
            val today = LocalDate.now().toString()
            val profile = prefs.getUserProfile()
            val existing = ensureTodayRow(today)
            val addedMeters = count * profile.strideMeters
            val addedKcal = count * (profile.weightKg / 70f) * 0.045f
            dao.upsertDay(
                existing.copy(
                    steps = existing.steps + count,
                    distanceMeters = existing.distanceMeters + addedMeters,
                    caloriesKcal = existing.caloriesKcal + addedKcal,
                    dailyGoal = profile.dailyStepGoal
                )
            )
        }
    }

    suspend fun resetTodayCounter() {
        mutex.withLock {
            val today = LocalDate.now().toString()
            val profile = prefs.getUserProfile()
            if (lastRawSensorValue >= 0f) {
                prefs.setLastSensorTotal(lastRawSensorValue)
            }
            needsBaselineAnchor = true
            prefs.setLastActiveDate(today)
            dao.upsertDay(
                DailyHealthEntity(
                    date = today,
                    steps = 0,
                    briskSeconds = 0,
                    cardioSeconds = 0,
                    postMealWalks = 0,
                    distanceMeters = 0f,
                    caloriesKcal = 0f,
                    dailyGoal = profile.dailyStepGoal
                )
            )
        }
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
