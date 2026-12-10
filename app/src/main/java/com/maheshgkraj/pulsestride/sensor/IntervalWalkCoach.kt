package com.maheshgkraj.pulsestride.sensor

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

enum class IntervalPhase(val title: String, val targetCadenceHint: String) {
    BRISK("Brisk Interval", "110+ SPM • Tall posture, swinging arms"),
    RECOVERY("Easy Recovery", "75–90 SPM • Relaxed breathing")
}

data class IntervalCoachState(
    val isRunning: Boolean = false,
    val totalMinutes: Int = 18,
    val remainingSeconds: Int = 18 * 60,
    val phaseRemainingSeconds: Int = 180,
    val phase: IntervalPhase = IntervalPhase.BRISK,
    val cycleNumber: Int = 1,
    val totalCycles: Int = 3
)

class IntervalWalkCoach(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    init {
        tts = TextToSpeech(appContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.US)
            isTtsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    fun speak(message: String) {
        if (!isTtsReady) return
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "pulsestride_coach")
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
