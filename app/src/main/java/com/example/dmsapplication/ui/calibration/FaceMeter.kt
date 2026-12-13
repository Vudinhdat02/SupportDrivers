// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.calibration

import android.content.Context
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.dmsapplication.ml.math.EarCalculator
import com.example.dmsapplication.ml.math.HeadPoseEstimator
import com.example.dmsapplication.ml.math.MarCalculator
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker

/** Measures eye opening, mouth opening and head pose on every camera frame while recording. */
class FaceMeter(context: Context) : ImageAnalysis.Analyzer {
    data class Sample(val ear: Float, val mar: Float, val head: HeadPoseEstimator.HeadAngles)

    private val landmarker = FaceLandmarker.createFromOptions(
        context,
        FaceLandmarker.FaceLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("face_landmarker.task").build())
            .setRunningMode(RunningMode.VIDEO)
            .setNumFaces(1)
            .build()
    )
    private val samples = mutableListOf<Sample>()
    @Volatile private var recording = false

    fun startRecording() {
        synchronized(samples) { samples.clear() }
        recording = true
    }

    fun stopRecording(): List<Sample> {
        recording = false
        return synchronized(samples) { samples.toList() }
    }

    override fun analyze(image: ImageProxy) {
        try {
            if (!recording) return
            val bitmap = image.toBitmap()
            val result = landmarker.detectForVideo(BitmapImageBuilder(bitmap).build(), SystemClock.elapsedRealtime())
            val face = result.faceLandmarks().firstOrNull() ?: return
            val head = HeadPoseEstimator.estimate(face) ?: return
            val ear = (EarCalculator.calculateEAR(LEFT_EYE.map { face[it] }) +
                EarCalculator.calculateEAR(RIGHT_EYE.map { face[it] })) / 2f
            val mar = MarCalculator.calculateMAR(face[13], face[14], face[78], face[308])
            synchronized(samples) { samples.add(Sample(ear, mar, head)) }
        } finally {
            image.close()
        }
    }

    fun close() = landmarker.close()

    private companion object {
        val LEFT_EYE = listOf(362, 385, 387, 263, 373, 380)
        val RIGHT_EYE = listOf(33, 160, 158, 133, 153, 144)
    }
}
