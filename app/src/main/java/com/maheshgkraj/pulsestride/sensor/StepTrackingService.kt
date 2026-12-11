package com.maheshgkraj.pulsestride.sensor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.maheshgkraj.pulsestride.MainActivity
import com.maheshgkraj.pulsestride.data.PulseStrideDatabase
import com.maheshgkraj.pulsestride.data.StepPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

class StepTrackingService : Service() {

    companion object {
        const val CHANNEL_ID = "pulsestride_live_steps"
        const val ALERT_CHANNEL_ID = "pulsestride_sedentary_alerts"
        const val NOTIFICATION_ID = 1001
        const val SEDENTARY_NOTIFICATION_ID = 1002
        const val EVENING_NUDGE_NOTIFICATION_ID = 1003

        fun start(context: Context) {
            val intent = Intent(context, StepTrackingService::class.java)
            context.startForegroundService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var sensorManager: StepSensorManager
    private lateinit var prefs: StepPreferences
    private var lastSedentaryAlertMs = 0L
    private var lastEveningNudgeDate = ""

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        sensorManager = StepSensorManager.getInstance(this)
        prefs = StepPreferences(this)

        startForeground(NOTIFICATION_ID, buildLiveNotification(0, 8000, 0, 0f, CadenceZone.IDLE))
        sensorManager.startListening()

        serviceScope.launch {
            val dao = PulseStrideDatabase.getInstance(applicationContext).healthDao()
            val today = LocalDate.now().toString()
            dao.observeDay(today).collectLatest { day ->
                val steps = day?.steps ?: 0
                val goal = day?.dailyGoal ?: 8000
                val kcal = (day?.caloriesKcal ?: 0f).toInt()
                val distKm = (day?.distanceMeters ?: 0f) / 1000f
                val zone = sensorManager.liveMetrics.value.zone
                val manager = getSystemService(NotificationManager::class.java)
                manager.notify(
                    NOTIFICATION_ID,
                    buildLiveNotification(steps, goal, kcal, distKm, zone)
                )
            }
        }

        serviceScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(10 * 60 * 1000L)
                checkSedentaryState()
                checkEveningGoalNudge()
            }
        }
    }

    private suspend fun checkSedentaryState() {
        val hour = LocalTime.now().hour
        if (hour !in 8..21) return

        val now = System.currentTimeMillis()
        val lastStep = prefs.getLastStepTimestamp()
        val inactiveMinutes = (now - lastStep) / 60_000L

        if (inactiveMinutes >= 50 && (now - lastSedentaryAlertMs) >= 60 * 60_000L) {
            lastSedentaryAlertMs = now
            val manager = getSystemService(NotificationManager::class.java)
            val alert = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Time for a 2-Minute Movement Reset")
                .setContentText("You have been still for 50 minutes. A brief walk boosts circulation and focus.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            manager.notify(SEDENTARY_NOTIFICATION_ID, alert)
        }
    }

    private suspend fun checkEveningGoalNudge() {
        val nowTime = LocalTime.now()
        val isEveningWindow = (nowTime.hour == 19 && nowTime.minute >= 30) || (nowTime.hour == 20 && nowTime.minute <= 30)
        if (!isEveningWindow) return

        val todayStr = LocalDate.now().toString()
        if (lastEveningNudgeDate == todayStr) return

        val dao = PulseStrideDatabase.getInstance(applicationContext).healthDao()
        val day = dao.getDay(todayStr) ?: return
        val remaining = day.dailyGoal - day.steps

        if (remaining in 1..2000) {
            lastEveningNudgeDate = todayStr
            val approxMinutes = (remaining / 100).coerceAtLeast(2)
            val openAppIntent = Intent(this, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                this, 1, openAppIntent, PendingIntent.FLAG_IMMUTABLE
            )
            val manager = getSystemService(NotificationManager::class.java)
            val nudge = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_directions)
                .setContentTitle("Almost at your daily goal")
                .setContentText(
                    String.format(
                        Locale.US,
                        "%,d steps left today—about %d brisk minutes gets you there.",
                        remaining,
                        approxMinutes
                    )
                )
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()
            manager.notify(EVENING_NUDGE_NOTIFICATION_ID, nudge)
        }
    }

    private fun buildLiveNotification(
        steps: Int,
        goal: Int,
        kcal: Int,
        distKm: Float,
        zone: CadenceZone
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, openAppIntent, PendingIntent.FLAG_IMMUTABLE
        )

        val percent = ((steps.toFloat() / goal.coerceAtLeast(1)) * 100).toInt().coerceIn(0, 100)
        val title = String.format(Locale.US, "%,d steps • %d kcal", steps, kcal)
        val statusText = if (zone == CadenceZone.IDLE) {
            String.format(Locale.US, "%.2f km • %d%% of %,d goal", distKm, percent, goal)
        } else {
            String.format(Locale.US, "%.2f km • %s (%d%%)", distKm, zone.label, percent)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle(title)
            .setContentText(statusText)
            .setProgress(goal, steps.coerceAtMost(goal), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        val liveChannel = NotificationChannel(
            CHANNEL_ID,
            "Live Step Counter",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows real-time step count, calories burned, and cadence progress"
            setShowBadge(false)
        }

        val alertChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "Movement & Goal Nudges",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "50-minute sedentary reminders and evening goal nudges"
        }

        manager.createNotificationChannel(liveChannel)
        manager.createNotificationChannel(alertChannel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        sensorManager.stopListening()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

