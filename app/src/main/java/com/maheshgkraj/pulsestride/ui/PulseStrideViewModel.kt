package com.maheshgkraj.pulsestride.ui

import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.maheshgkraj.pulsestride.data.CsvReportExporter
import com.maheshgkraj.pulsestride.data.DailyHealthEntity
import com.maheshgkraj.pulsestride.data.DailyWellnessState
import com.maheshgkraj.pulsestride.data.PulseStrideDatabase
import com.maheshgkraj.pulsestride.data.StepPreferences
import com.maheshgkraj.pulsestride.data.UserHealthProfile
import com.maheshgkraj.pulsestride.data.WellnessStore
import com.maheshgkraj.pulsestride.sensor.IntervalCoachState
import com.maheshgkraj.pulsestride.sensor.IntervalPhase
import com.maheshgkraj.pulsestride.sensor.IntervalWalkCoach
import com.maheshgkraj.pulsestride.sensor.LiveMetrics
import com.maheshgkraj.pulsestride.sensor.StepSensorManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate

data class PostMealWalkState(
    val isRunning: Boolean = false,
    val selectedDurationMinutes: Int = 10,
    val remainingSeconds: Int = 600,
    val stepsDuringWalk: Int = 0
)

class PulseStrideViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = PulseStrideDatabase.getInstance(application).healthDao()
    private val prefs = StepPreferences(application)
    private val wellnessStore = WellnessStore(application)
    private val foregroundSensor = StepSensorManager.getInstance(application)
    private val intervalCoach = IntervalWalkCoach(application)
    private val csvExporter = CsvReportExporter(application)

    private val todayStr: String
        get() = LocalDate.now().toString()

    val todayHealth: StateFlow<DailyHealthEntity?> = dao.observeDay(todayStr)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val recentHistory: StateFlow<List<DailyHealthEntity>> = dao.observeRecentDays(7)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wellnessState: StateFlow<DailyWellnessState> = wellnessStore.wellnessFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DailyWellnessState())

    val liveMetrics: StateFlow<LiveMetrics> = foregroundSensor.liveMetrics

    private val _userProfile = MutableStateFlow(UserHealthProfile())
    val userProfile: StateFlow<UserHealthProfile> = _userProfile.asStateFlow()

    private val _postMealState = MutableStateFlow(PostMealWalkState())
    val postMealState: StateFlow<PostMealWalkState> = _postMealState.asStateFlow()

    private val _intervalState = MutableStateFlow(IntervalCoachState())
    val intervalState: StateFlow<IntervalCoachState> = _intervalState.asStateFlow()

    private val _shareIntent = MutableSharedFlow<Intent?>()
    val shareIntent: SharedFlow<Intent?> = _shareIntent.asSharedFlow()

    private var walkTimerJob: Job? = null
    private var intervalTimerJob: Job? = null
    private var walkBaselineSteps: Int = 0

    init {
        foregroundSensor.startListening()
        viewModelScope.launch {
            _userProfile.value = prefs.getUserProfile()
        }
    }

    fun addWater(deltaMl: Int) {
        viewModelScope.launch {
            wellnessStore.addWater(deltaMl)
        }
    }

    fun adjustWeight(deltaKg: Float) {
        viewModelScope.launch {
            val next = (wellnessState.value.latestWeightKg + deltaKg).coerceIn(30f, 250f)
            wellnessStore.setWeight(next)
            val profile = _userProfile.value
            prefs.saveUserProfile(profile.heightCm, next, profile.dailyStepGoal)
            _userProfile.value = profile.copy(weightKg = next)
        }
    }

    fun addDebugSteps(count: Int = 100) {
        viewModelScope.launch {
            foregroundSensor.addTestSteps(count)
        }
    }

    fun resetTodaySteps() {
        viewModelScope.launch {
            foregroundSensor.resetTodayCounter()
        }
    }

    fun exportCsvReport() {
        viewModelScope.launch {
            val intent = csvExporter.exportAllLogs(dao)
            _shareIntent.emit(intent)
        }
    }

    fun selectPostMealDuration(minutes: Int) {
        if (_postMealState.value.isRunning) return
        _postMealState.value = PostMealWalkState(
            isRunning = false,
            selectedDurationMinutes = minutes,
            remainingSeconds = minutes * 60,
            stepsDuringWalk = 0
        )
    }

    fun togglePostMealWalk() {
        val current = _postMealState.value
        if (current.isRunning) {
            walkTimerJob?.cancel()
            _postMealState.value = current.copy(
                isRunning = false,
                remainingSeconds = current.selectedDurationMinutes * 60
            )
            return
        }

        walkBaselineSteps = todayHealth.value?.steps ?: 0
        val totalSeconds = current.selectedDurationMinutes * 60
        _postMealState.value = current.copy(
            isRunning = true,
            remainingSeconds = totalSeconds,
            stepsDuringWalk = 0
        )

        walkTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (isActive && remaining > 0) {
                delay(1000L)
                remaining--
                val currentTotalSteps = todayHealth.value?.steps ?: walkBaselineSteps
                val walkSteps = (currentTotalSteps - walkBaselineSteps).coerceAtLeast(0)
                _postMealState.value = _postMealState.value.copy(
                    remainingSeconds = remaining,
                    stepsDuringWalk = walkSteps
                )
            }
            if (remaining == 0) {
                completePostMealWalk()
            }
        }
    }

    private suspend fun completePostMealWalk() {
        triggerCompletionHaptic()
        intervalCoach.speak("Post-meal walk complete. Great job supporting your metabolism.")
        val today = todayStr
        if (dao.getDay(today) == null) {
            dao.upsertDay(DailyHealthEntity(date = today, dailyGoal = _userProfile.value.dailyStepGoal))
        }
        dao.incrementPostMealWalk(today)
        val duration = _postMealState.value.selectedDurationMinutes
        _postMealState.value = PostMealWalkState(
            isRunning = false,
            selectedDurationMinutes = duration,
            remainingSeconds = duration * 60,
            stepsDuringWalk = 0
        )
    }

    fun selectIntervalTotalMinutes(minutes: Int) {
        if (_intervalState.value.isRunning) return
        val cycles = (minutes / 6).coerceAtLeast(1)
        _intervalState.value = IntervalCoachState(
            isRunning = false,
            totalMinutes = minutes,
            remainingSeconds = minutes * 60,
            phaseRemainingSeconds = 180,
            phase = IntervalPhase.BRISK,
            cycleNumber = 1,
            totalCycles = cycles
        )
    }

    fun toggleIntervalWorkout() {
        val current = _intervalState.value
        if (current.isRunning) {
            intervalTimerJob?.cancel()
            _intervalState.value = IntervalCoachState(
                isRunning = false,
                totalMinutes = current.totalMinutes,
                remainingSeconds = current.totalMinutes * 60,
                phaseRemainingSeconds = 180,
                phase = IntervalPhase.BRISK,
                cycleNumber = 1,
                totalCycles = current.totalCycles
            )
            return
        }

        val totalSec = current.totalMinutes * 60
        var phase = IntervalPhase.BRISK
        var phaseLeft = 180
        var cycle = 1

        _intervalState.value = current.copy(
            isRunning = true,
            remainingSeconds = totalSec,
            phaseRemainingSeconds = phaseLeft,
            phase = phase,
            cycleNumber = cycle
        )
        intervalCoach.speak("Cycle $cycle. Brisk pace for three minutes.")

        intervalTimerJob = viewModelScope.launch {
            var remaining = totalSec
            while (isActive && remaining > 0) {
                delay(1000L)
                remaining--
                phaseLeft--

                if (phaseLeft <= 0 && remaining > 0) {
                    if (phase == IntervalPhase.BRISK) {
                        phase = IntervalPhase.RECOVERY
                        phaseLeft = 180
                        triggerCompletionHaptic()
                        intervalCoach.speak("Easy recovery pace for three minutes.")
                    } else {
                        phase = IntervalPhase.BRISK
                        phaseLeft = 180
                        cycle = (cycle + 1).coerceAtMost(current.totalCycles)
                        triggerCompletionHaptic()
                        intervalCoach.speak("Cycle $cycle. Brisk pace for three minutes.")
                    }
                }

                _intervalState.value = _intervalState.value.copy(
                    remainingSeconds = remaining,
                    phaseRemainingSeconds = phaseLeft.coerceAtLeast(0),
                    phase = phase,
                    cycleNumber = cycle
                )
            }

            if (remaining == 0) {
                delay(1500L)
                triggerCompletionHaptic()
                intervalCoach.speak("Interval walking session finished. Well done.")
                _intervalState.value = IntervalCoachState(
                    isRunning = false,
                    totalMinutes = current.totalMinutes,
                    remainingSeconds = current.totalMinutes * 60,
                    phaseRemainingSeconds = 180,
                    phase = IntervalPhase.BRISK,
                    cycleNumber = 1,
                    totalCycles = current.totalCycles
                )
            }
        }
    }

    fun saveProfile(heightCm: Float, weightKg: Float, dailyGoal: Int) {
        viewModelScope.launch {
            prefs.saveUserProfile(heightCm, weightKg, dailyGoal)
            wellnessStore.setWeight(weightKg)
            _userProfile.value = UserHealthProfile(heightCm, weightKg, dailyGoal)
            val existing = dao.getDay(todayStr)
            if (existing != null) {
                dao.upsertDay(existing.copy(dailyGoal = dailyGoal))
            } else {
                dao.upsertDay(DailyHealthEntity(date = todayStr, dailyGoal = dailyGoal))
            }
        }
    }

    private fun triggerCompletionHaptic() {
        val ctx = getApplication<Application>()
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = ctx.getSystemService(VibratorManager::class.java)
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Vibrator::class.java)
        }
        vibrator?.vibrate(VibrationEffect.createOneShot(450, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    override fun onCleared() {
        intervalCoach.shutdown()
        walkTimerJob?.cancel()
        intervalTimerJob?.cancel()
        super.onCleared()
    }
}
