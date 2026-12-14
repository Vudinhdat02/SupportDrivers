// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.alert

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.StringRes
import com.example.dmsapplication.R
import com.example.dmsapplication.drive.DriveSettings

/**
 * Turns an alert level into sound, voice and vibration.
 * Level 1: one short buzz and a spoken warning. Level 2: the warning is repeated every few
 * seconds with a vibration that gets stronger, until the driver is fine again.
 */
class AlertPlayer(
    private val context: Context,
    private val speaker: AlertSpeaker,
    private val settings: DriveSettings
) {
    private val main = Handler(Looper.getMainLooper())
    private val tone = ToneGenerator(AudioManager.STREAM_ALARM, 90)
    private val vibrator: Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

    private var level = 0
    @StringRes private var message = R.string.voice_drowsy
    private val repeatWarning = Runnable { repeatLevelTwo() }

    fun setLevel(newLevel: Int, @StringRes newMessage: Int) {
        message = newMessage
        if (newLevel == level) return
        level = newLevel
        main.removeCallbacks(repeatWarning)
        when (newLevel) {
            0 -> {
                vibrator.cancel()
                speaker.stopTalking()
            }
            1 -> {
                buzz(SHORT_BUZZ)
                beep()
                speak(newMessage)
            }
            else -> {
                buzzStronger()
                beep()
                announce(context.getString(newMessage), urgent = true)
                main.postDelayed(repeatWarning, REPEAT_MS)
            }
        }
    }

    /** One-off cue for short events such as a yawn or harsh braking. */
    fun cue(@StringRes text: Int) {
        if (level > 0) return
        buzz(SHORT_BUZZ)
        beep()
        speak(text)
    }

    fun announce(text: String, urgent: Boolean = false) {
        if (settings.voice) speaker.say(text, urgent)
    }

    /**
     * One tick of the crash countdown. The tone is a single steady note: the old double
     * pip was so short that the second half sounded like a click. No tick while the
     * voice is still reading, so the warning is heard in full.
     */
    fun tick() {
        if (speaker.isSpeaking) return
        tone.startTone(BEEP_TONE, BEEP_MS)
    }

    fun release() {
        main.removeCallbacksAndMessages(null)
        vibrator.cancel()
        tone.release()
    }

    private fun repeatLevelTwo() {
        if (level < 2) return
        beep()
        speak(message)
        main.postDelayed(repeatWarning, REPEAT_MS)
    }

    private fun speak(@StringRes text: Int, urgent: Boolean = false) =
        announce(context.getString(text), urgent)

    // A beep on top of the spoken warning sounds like a click that cuts the words, so the
    // beep is only the fallback for phones that cannot speak or when the voice is turned off.
    private fun beep() {
        if (settings.voice && speaker.canSpeak) return
        tone.startTone(BEEP_TONE, BEEP_MS)
    }

    private fun buzz(durationMs: Long) {
        if (!settings.vibrate) return
        vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    // Each pulse is longer and stronger than the one before; the last pair keeps
    // repeating at full strength until the alert ends.
    private fun buzzStronger() {
        if (!settings.vibrate) return
        val timings = longArrayOf(0, 200, 150, 300, 150, 450, 150, 700, 300)
        val strength = intArrayOf(0, 80, 0, 140, 0, 200, 0, 255, 0)
        val effect = if (vibrator.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(timings, strength, 7)
        } else {
            VibrationEffect.createWaveform(timings, 7)
        }
        vibrator.vibrate(effect)
    }

    private companion object {
        const val SHORT_BUZZ = 250L
        const val BEEP_TONE = ToneGenerator.TONE_DTMF_0
        const val BEEP_MS = 200
        const val REPEAT_MS = 4_500L
    }
}
