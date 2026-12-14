// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.alert

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.dmsapplication.ui.account.language.AppLanguage
import java.util.Locale

/**
 * The only text-to-speech engine of the app. It lives as long as a drive and every call
 * runs on the main thread, so two alerts can never cut each other off mid-word.
 */
class AlertSpeaker(context: Context, private val onVoiceMissing: () -> Unit) : TextToSpeech.OnInitListener {
    private data class Line(val text: String, val urgent: Boolean)

    private val main = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .build()
    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private var voiceMissing = false
    private var waiting: Line? = null
    private var lastSpokenAt = 0L
    private var lastText = ""
    private var lineNumber = 0

    val isSpeaking: Boolean get() = ready && tts.isSpeaking

    /** False once it is known that the phone has no voice for the app language. */
    val canSpeak: Boolean get() = !voiceMissing

    override fun onInit(status: Int) {
        main.post { setUp(status) }
    }

    private fun setUp(status: Int) {
        val languageOk = status == TextToSpeech.SUCCESS && tts.setLanguage(voiceLocale()) >= TextToSpeech.LANG_AVAILABLE
        if (!languageOk) {
            voiceMissing = true
            waiting = null
            onVoiceMissing()
            return
        }
        tts.setAudioAttributes(attributes)
        tts.setOnUtteranceProgressListener(progressListener)
        ready = true
        waiting?.let(::speakNow)
        waiting = null
    }

    /**
     * Normal lines are skipped while another line is playing or within [GAP_MS] of the last
     * one; urgent lines interrupt. The same sentence is never repeated within [SAME_LINE_MS].
     */
    fun say(text: String, urgent: Boolean = false) {
        main.post {
            val line = Line(text, urgent)
            val sinceLast = SystemClock.elapsedRealtime() - lastSpokenAt
            when {
                voiceMissing -> Unit
                text == lastText && sinceLast < SAME_LINE_MS -> Unit
                !ready -> if (waiting == null || urgent) waiting = line
                urgent -> speakNow(line)
                tts.isSpeaking || sinceLast < GAP_MS -> Unit
                else -> speakNow(line)
            }
        }
    }

    /** Cuts a warning that is still being read once the driver is fine again. */
    fun stopTalking() = main.post {
        waiting = null
        if (ready) tts.stop()
    }

    fun shutdown() {
        main.post {
            ready = false
            tts.stop()
            tts.shutdown()
            audio.abandonAudioFocusRequest(focus)
        }
    }

    private fun speakNow(line: Line) {
        lastSpokenAt = SystemClock.elapsedRealtime()
        lastText = line.text
        val id = "line_${lineNumber++}"
        audio.requestAudioFocus(focus)
        val mode = if (line.urgent) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts.speak(line.text, mode, null, id)
    }

    private fun finished() = main.post {
        if (!tts.isSpeaking) audio.abandonAudioFocusRequest(focus)
    }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit
        override fun onDone(utteranceId: String?) { finished() }
        @Deprecated("Required override on older API levels")
        override fun onError(utteranceId: String?) { finished() }
        override fun onStop(utteranceId: String?, interrupted: Boolean) { finished() }
    }

    private fun voiceLocale(): Locale =
        if (AppLanguage.current() == AppLanguage.ENGLISH) Locale.US else Locale("vi", "VN")

    private companion object {
        const val GAP_MS = 4_000L
        const val SAME_LINE_MS = 10_000L
    }
}
