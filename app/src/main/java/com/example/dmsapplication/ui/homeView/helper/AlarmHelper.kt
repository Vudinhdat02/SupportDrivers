// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.homeView.helper

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.dmsapplication.R

class AlarmHelper(private val context: Context) {
    private enum class AlertType { WARNING, REST }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val toneGenerator = ToneGenerator(AudioManager.STREAM_ALARM, 100)
    private val audioAttributes = AudioAttributes.Builder()
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .setUsage(AudioAttributes.USAGE_ALARM)
        .build()

    private var warningPlayer: MediaPlayer? = null
    private var restPlayer: MediaPlayer? = null
    private var currentAlert: AlertType? = null
    private var warningRequested = false
    private var restPending = false
    private var released = false

    private val startSpeechRunnable = Runnable { startSpeech() }
    private val repeatWarningRunnable = Runnable { playNextIfNeeded() }
    private val delayedStopRunnable = Runnable {
        warningRequested = false
        mainHandler.removeCallbacks(repeatWarningRunnable)
    }

    init {
        warningPlayer = createPlayer(R.raw.warning, AlertType.WARNING)
        restPlayer = createPlayer(R.raw.ngap, AlertType.REST)
    }

    private fun createPlayer(resourceId: Int, type: AlertType): MediaPlayer? = try {
        MediaPlayer.create(
            context,
            resourceId,
            audioAttributes,
            AudioManager.AUDIO_SESSION_ID_GENERATE
        )?.apply {
            isLooping = false
            setOnCompletionListener { onPlaybackFinished(type) }
            setOnErrorListener { _, what, extra ->
                Log.e(TAG, "Unable to play $type alert: what=$what, extra=$extra")
                onPlaybackFinished(type)
                true
            }
        }
    } catch (exception: Exception) {
        Log.e(TAG, "Unable to prepare $type alert", exception)
        null
    }

    fun playAlert() = runOnMainThread {
        if (released) return@runOnMainThread
        mainHandler.removeCallbacks(delayedStopRunnable)
        warningRequested = true
        playNextIfNeeded()
    }

    fun playRestAlert() = runOnMainThread {
        if (released || restPending || currentAlert == AlertType.REST) {
            return@runOnMainThread
        }
        restPending = true
        playNextIfNeeded()
    }

    /**
     * A normal detection must remain stable briefly before warning repetition stops.
     * Immediate mode is reserved for disabling monitoring or leaving the Home screen.
     */
    fun stopAlert(immediate: Boolean = false) = runOnMainThread {
        if (released) return@runOnMainThread
        mainHandler.removeCallbacks(delayedStopRunnable)
        if (immediate) {
            stopImmediately()
        } else {
            mainHandler.postDelayed(delayedStopRunnable, NORMAL_STABILITY_MS)
        }
    }

    private fun playNextIfNeeded() {
        if (released || currentAlert != null) return

        val nextAlert = when {
            restPending -> AlertType.REST
            warningRequested -> AlertType.WARNING
            else -> return
        }

        currentAlert = nextAlert
        toneGenerator.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, BEEP_DURATION_MS)
        mainHandler.removeCallbacks(startSpeechRunnable)
        mainHandler.postDelayed(startSpeechRunnable, SPEECH_DELAY_MS)
    }

    private fun startSpeech() {
        val type = currentAlert ?: return
        if (type == AlertType.WARNING && !warningRequested) {
            onPlaybackFinished(type)
            return
        }

        val player = when (type) {
            AlertType.WARNING -> warningPlayer
            AlertType.REST -> restPlayer
        }

        if (player == null) {
            Log.e(TAG, "MediaPlayer is unavailable for $type alert")
            onPlaybackFinished(type)
            return
        }

        try {
            player.seekTo(0)
            player.start()
        } catch (exception: IllegalStateException) {
            Log.e(TAG, "MediaPlayer entered an invalid state for $type alert", exception)
            onPlaybackFinished(type)
        }
    }

    private fun onPlaybackFinished(type: AlertType) {
        if (released || currentAlert != type) return
        currentAlert = null

        if (type == AlertType.REST) {
            restPending = false
        }

        mainHandler.removeCallbacks(repeatWarningRunnable)
        when {
            restPending -> playNextIfNeeded()
            warningRequested -> mainHandler.postDelayed(repeatWarningRunnable, REPEAT_DELAY_MS)
        }
    }

    private fun stopImmediately() {
        warningRequested = false
        restPending = false
        currentAlert = null
        mainHandler.removeCallbacks(startSpeechRunnable)
        mainHandler.removeCallbacks(repeatWarningRunnable)
        toneGenerator.stopTone()

        listOfNotNull(warningPlayer, restPlayer).forEach { player ->
            try {
                if (player.isPlaying) player.pause()
                player.seekTo(0)
            } catch (exception: IllegalStateException) {
                Log.w(TAG, "Unable to reset alert player", exception)
            }
        }
    }

    fun release() = runOnMainThread {
        if (released) return@runOnMainThread
        stopImmediately()
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        toneGenerator.release()
        warningPlayer?.release()
        restPlayer?.release()
        warningPlayer = null
        restPlayer = null
    }

    private inline fun runOnMainThread(crossinline action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post { action() }
        }
    }

    private companion object {
        const val TAG = "AlarmHelper"
        const val BEEP_DURATION_MS = 200
        const val SPEECH_DELAY_MS = 300L
        const val NORMAL_STABILITY_MS = 750L
        const val REPEAT_DELAY_MS = 1_000L
    }
}
