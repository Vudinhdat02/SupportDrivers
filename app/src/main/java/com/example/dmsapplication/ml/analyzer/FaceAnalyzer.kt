// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ml.analyzer

import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.dmsapplication.ml.DriverProfile
import com.example.dmsapplication.ml.math.EarCalculator
import com.example.dmsapplication.ml.math.HeadPoseEstimator
import com.example.dmsapplication.ml.math.MarCalculator
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import kotlin.math.abs

class FaceAnalyzer(
    private val faceLandmarker: FaceLandmarker,
    private val profile: DriverProfile,
    private val onReading: (FaceReading) -> Unit
) : ImageAnalysis.Analyzer {

    @Volatile var sunglassesMode = false
    @Volatile var detectYawn = true
    @Volatile var earThreshold = profile.earThreshold

    @Volatile var lastFrame: Bitmap? = null
        private set
    @Volatile var lastFrameRotation = 0
        private set

    private val closedEyes = Timer(EYES_CLOSED_MS)
    private val headTurned = Timer(HEAD_TURNED_MS)
    private val faceLost = Timer(FACE_LOST_MS)
    private val mouthOpen = Timer(YAWN_MS)
    private val earHistory = ArrayDeque<Float>()
    private var lastYawnAt = 0L
    private var frameNumber = 0
    private var tooDark = false

    override fun analyze(image: ImageProxy) {
        try {
            val bitmap = image.toBitmap()
            lastFrame = bitmap
            lastFrameRotation = image.imageInfo.rotationDegrees
            if (frameNumber++ % BRIGHTNESS_EVERY_N_FRAMES == 0) tooDark = averageBrightness(bitmap) < DARK_LIMIT

            val now = SystemClock.elapsedRealtime()
            val result = faceLandmarker.detectForVideo(BitmapImageBuilder(bitmap).build(), now)
            val face = result.faceLandmarks().firstOrNull()
            // MediaPipe still guesses a whole face when only part of it is in the picture, and the
            // guessed eyes look closed. Such a face counts as missing, not as a sleepy driver.
            val usable = face?.takeIf(::eyesInFrame)
            val reading = if (usable == null) readMissingFace(now) else readFace(usable, now)
            onReading(reading.copy(result = if (usable == null) null else result))
        } catch (e: RuntimeException) {
            // One bad frame must not stop the analysis of the next ones.
            Log.w("FaceAnalyzer", "frame skipped", e)
        } finally {
            image.close()
        }
    }

    fun reset() {
        closedEyes.reset()
        headTurned.reset()
        faceLost.reset()
        mouthOpen.reset()
        earHistory.clear()
    }

    private fun readFace(face: List<NormalizedLandmark>, now: Long): FaceReading {
        faceLost.reset()
        val angles = HeadPoseEstimator.estimate(face)
        val turned = angles != null && profile.isHeadTurned(angles)

        val ear = smoothedEar(face)
        val mouthWidth = abs(face[MOUTH_RIGHT].x() - face[MOUTH_LEFT].x())
        // Seen from the side or from above the eyes look narrow, so they are only judged when
        // the driver faces the camera; a turned head is reported as distraction instead.
        val eyesShut = !sunglassesMode && !turned && ear < earThreshold && mouthWidth < WIDE_SMILE

        val mar = MarCalculator.calculateMAR(face[LIP_TOP], face[LIP_BOTTOM], face[LIP_LEFT], face[LIP_RIGHT])
        val yawning = detectYawn && mar > profile.marThreshold

        return FaceReading(
            faceFound = true,
            eyesClosedTooLong = closedEyes.update(eyesShut, now),
            eyesOpen = !eyesShut && !yawning,
            headTurnedTooLong = headTurned.update(turned, now),
            faceLostTooLong = false,
            yawnStarted = isNewYawn(yawning, now),
            tooDark = tooDark,
            result = null
        )
    }

    private fun readMissingFace(now: Long): FaceReading {
        closedEyes.reset()
        headTurned.reset()
        mouthOpen.reset()
        earHistory.clear()
        return FaceReading(
            faceFound = false,
            eyesClosedTooLong = false,
            eyesOpen = false,
            headTurnedTooLong = false,
            faceLostTooLong = profile.isCalibrated && faceLost.update(true, now),
            yawnStarted = false,
            tooDark = tooDark,
            result = null
        )
    }

    private fun eyesInFrame(face: List<NormalizedLandmark>): Boolean =
        (LEFT_EYE + RIGHT_EYE + LIP_TOP + LIP_BOTTOM).all { i ->
            face[i].x() in EDGE..1f - EDGE && face[i].y() in EDGE..1f - EDGE
        }

    private fun smoothedEar(face: List<NormalizedLandmark>): Float {
        val left = EarCalculator.calculateEAR(LEFT_EYE.map { face[it] })
        val right = EarCalculator.calculateEAR(RIGHT_EYE.map { face[it] })
        if (earHistory.size >= SMOOTH_FRAMES) earHistory.removeFirst()
        earHistory.addLast((left + right) / 2f)
        return earHistory.average().toFloat()
    }

    private fun isNewYawn(yawning: Boolean, now: Long): Boolean {
        val longEnough = mouthOpen.update(yawning, now)
        if (!longEnough || now - lastYawnAt < YAWN_COOLDOWN_MS) return false
        lastYawnAt = now
        return true
    }

    private fun averageBrightness(bitmap: Bitmap): Int {
        val stepX = (bitmap.width / 16).coerceAtLeast(1)
        val stepY = (bitmap.height / 16).coerceAtLeast(1)
        var total = 0L
        var count = 0
        for (y in 0 until bitmap.height step stepY) {
            for (x in 0 until bitmap.width step stepX) {
                val pixel = bitmap.getPixel(x, y)
                total += ((pixel shr 16 and 0xFF) + (pixel shr 8 and 0xFF) + (pixel and 0xFF)) / 3
                count++
            }
        }
        return if (count == 0) 255 else (total / count).toInt()
    }

    /** True once a condition has held without a break for [limitMs]. */
    private class Timer(private val limitMs: Long) {
        private var since = 0L

        fun update(active: Boolean, now: Long): Boolean {
            if (!active) {
                since = 0L
                return false
            }
            if (since == 0L) since = now
            return now - since >= limitMs
        }

        fun reset() { since = 0L }
    }

    private companion object {
        const val EYES_CLOSED_MS = 800L
        const val HEAD_TURNED_MS = 1_000L
        const val FACE_LOST_MS = 2_000L
        const val YAWN_MS = 800L
        const val YAWN_COOLDOWN_MS = 3_000L
        const val SMOOTH_FRAMES = 3
        const val WIDE_SMILE = 0.5f
        const val EDGE = 0.02f
        const val DARK_LIMIT = 40
        const val BRIGHTNESS_EVERY_N_FRAMES = 30

        val LEFT_EYE = listOf(362, 385, 387, 263, 373, 380)
        val RIGHT_EYE = listOf(33, 160, 158, 133, 153, 144)
        const val MOUTH_LEFT = 61
        const val MOUTH_RIGHT = 291
        const val LIP_TOP = 13
        const val LIP_BOTTOM = 14
        const val LIP_LEFT = 78
        const val LIP_RIGHT = 308
    }
}
