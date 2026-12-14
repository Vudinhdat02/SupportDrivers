// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.alert

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.dmsapplication.ui.account.language.AppLanguage

/**
 * Listens for a few seconds right after a spoken prompt so the driver can answer
 * without touching the phone. If speech recognition is missing, the app simply relies
 * on its automatic behaviour.
 */
class VoiceCommands(private val context: Context, private val onCommand: (Command) -> Unit) {
    enum class Command { I_AM_AWAKE, FIND_REST_STOP, CANCEL }

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    private val stopListening = Runnable { recognizer?.stopListening() }

    val isListening: Boolean get() = listening

    private val available: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun listen() {
        main.post {
            if (listening || !available) return@post
            val engine = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
                it.setRecognitionListener(listener)
                recognizer = it
            }
            listening = true
            engine.startListening(recognizerIntent())
            main.postDelayed(stopListening, LISTEN_MS)
        }
    }

    fun release() {
        main.post {
            main.removeCallbacks(stopListening)
            recognizer?.destroy()
            recognizer = null
            listening = false
        }
    }

    private fun recognizerIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (AppLanguage.current() == AppLanguage.ENGLISH) "en-US" else "vi-VN")
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
    }

    private fun match(heard: String): Command? {
        val text = heard.lowercase()
        return when {
            "tỉnh" in text || "awake" in text -> Command.I_AM_AWAKE
            "trạm" in text || "dừng nghỉ" in text || "rest" in text -> Command.FIND_REST_STOP
            "hủy" in text || "huỷ" in text || "ổn" in text || "cancel" in text || "okay" in text -> Command.CANCEL
            else -> null
        }
    }

    private val listener = object : RecognitionListener {
        override fun onResults(results: Bundle?) {
            done()
            val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            heard.firstNotNullOfOrNull(::match)?.let(onCommand)
        }

        override fun onError(error: Int) = done()
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun done() {
        listening = false
        main.removeCallbacks(stopListening)
    }

    private companion object {
        const val LISTEN_MS = 5_000L
    }
}
