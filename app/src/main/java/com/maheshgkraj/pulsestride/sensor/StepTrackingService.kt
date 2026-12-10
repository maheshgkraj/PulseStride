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

class StepTrackingService : Service() {

    companion object {
        const val CHANNEL_ID = "pulsestride_live_steps"
        const val ALERT_CHANNEL_ID = "pulsestride_sedentary_alerts"
        const val NOTIFICATION_ID = 1001
        const val SEDENTARY_NOTIFICATION_ID = 1002

        fun start(context: Context) {
            val intent = Intent(context, StepTrackingService::class.java)
            context.startForegroundService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var sensorManager: StepSensorManager
    private lateinit var prefs: StepPreferences
    private var lastSedentaryAlertMs = 0L

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        sensorManager = StepSensorManager(this)
        prefs = StepPreferences(this)

        startForeground(NOTIFICATION_ID, buildLiveNotification(0, 8000, CadenceZone.IDLE))
        sensorManager.startListening()

        // Observe today's steps and keep the persistent notification updated
        serviceScope.launch {
            val dao = PulseStrideDatabase.getInstance(applicationContext).healthDao()
            val today = LocalDate.now().toString()
            dao.observeDay(today).collectLatest { day ->
                val steps = day?.steps ?: 0
                val goal = day?.dailyGoal ?: 8000
                val zone = sensorManager.liveMetrics.value.zone
                val manager = getSystemService(NotificationManager::class.java)
                manager.notify(NOTIFICATION_ID, buildLiveNotification(steps, goal, zone))
            }
        }

        // Check every 10 minutes if user has been inactive for 50+ minutes during daytime (8 AM - 9 PM)
        serviceScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(10 * 60 * 1000L)
                checkSedentaryState()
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

    private fun buildLiveNotification(steps: Int, goal: Int, zone: CadenceZone): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, openAppIntent, PendingIntent.FLAG_IMMUTABLE
        )

        val percent = ((steps.toFloat() / goal.coerceAtLeast(1)) * 100).toInt().coerceIn(0, 100)
        val statusText = if (zone == CadenceZone.IDLE) {
            "$percent% of $goal daily goal"
        } else {
            "${zone.label} • $percent% of goal"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle("$steps steps today")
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
            description = "Shows real-time step count and cadence progress"
            setShowBadge(false)
        }

        val alertChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "Sedentary Movement Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Gentle nudges after 50 minutes of inactivity"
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
