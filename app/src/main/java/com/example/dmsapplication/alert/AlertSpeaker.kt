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
    private data class Line(val text: String, val urgent: Boolean, val then: (() -> Unit)?)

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
    private val afterLine = mutableMapOf<String, () -> Unit>()
    private var ready = false
    private var voiceMissing = false
    private var waiting: Line? = null
    private var lastSpokenAt = 0L
    private var lineNumber = 0

    val isSpeaking: Boolean get() = ready && tts.isSpeaking

    override fun onInit(status: Int) {
        main.post { setUp(status) }
    }

    private fun setUp(status: Int) {
        val languageOk = status == TextToSpeech.SUCCESS && tts.setLanguage(voiceLocale()) >= TextToSpeech.LANG_AVAILABLE
        if (!languageOk) {
            voiceMissing = true
            waiting?.then?.invoke()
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
     * Normal lines are skipped while another line is playing or within [COOLDOWN_MS] of the
     * last one; urgent lines interrupt. [then] runs after the line ends (or at once without a voice).
     */
    fun say(text: String, urgent: Boolean = false, then: (() -> Unit)? = null) {
        main.post {
            val line = Line(text, urgent, then)
            when {
                voiceMissing -> then?.invoke()
                !ready -> if (waiting == null || urgent) waiting = line
                urgent -> speakNow(line)
                tts.isSpeaking || SystemClock.elapsedRealtime() - lastSpokenAt < COOLDOWN_MS -> Unit
                else -> speakNow(line)
            }
        }
    }

    fun shutdown() {
        main.post {
            ready = false
            tts.stop()
            tts.shutdown()
            audio.abandonAudioFocusRequest(focus)
            afterLine.clear()
        }
    }

    private fun speakNow(line: Line) {
        lastSpokenAt = SystemClock.elapsedRealtime()
        val id = "line_${lineNumber++}"
        line.then?.let { afterLine[id] = it }
        audio.requestAudioFocus(focus)
        val mode = if (line.urgent) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts.speak(line.text, mode, null, id)
    }

    private fun finished(id: String?) = main.post {
        if (!tts.isSpeaking) audio.abandonAudioFocusRequest(focus)
        id?.let { afterLine.remove(it)?.invoke() }
    }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit
        override fun onDone(utteranceId: String?) { finished(utteranceId) }
        @Deprecated("Required override on older API levels")
        override fun onError(utteranceId: String?) { finished(utteranceId) }
        override fun onStop(utteranceId: String?, interrupted: Boolean) { finished(utteranceId) }
    }

    private fun voiceLocale(): Locale =
        if (AppLanguage.current() == AppLanguage.ENGLISH) Locale.US else Locale("vi", "VN")

    private companion object {
        const val COOLDOWN_MS = 4_000L
    }
}
