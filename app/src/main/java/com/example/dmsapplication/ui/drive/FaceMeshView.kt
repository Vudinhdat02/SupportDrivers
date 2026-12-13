// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.drive

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.dmsapplication.R
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult

/** Draws the face mesh over the camera picture in the colour of the current alert level. */
class FaceMeshView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private var result: FaceLandmarkerResult? = null
    private val paint = Paint().apply {
        strokeWidth = 2f
        style = Paint.Style.STROKE
        alpha = 200
    }

    fun show(faceResult: FaceLandmarkerResult?, alertLevel: Int) {
        result = faceResult
        paint.color = ContextCompat.getColor(context, colorForLevel(alertLevel))
        paint.alpha = 200
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val faces = result?.faceLandmarks() ?: return
        // Camera frames arrive sideways and unmirrored, so turn the canvas to match the preview.
        canvas.save()
        canvas.rotate(270f, width / 2f, height / 2f)
        canvas.scale(height.toFloat() / width, -width.toFloat() / height, width / 2f, height / 2f)
        for (face in faces) {
            for (line in FaceLandmarker.FACE_LANDMARKS_TESSELATION) {
                val start = face[line.start()]
                val end = face[line.end()]
                canvas.drawLine(start.x() * width, start.y() * height, end.x() * width, end.y() * height, paint)
            }
        }
        canvas.restore()
    }

    companion object {
        fun colorForLevel(level: Int): Int = when (level) {
            0 -> R.color.hud_safe
            1 -> R.color.hud_warning
            else -> R.color.hud_danger
        }
    }
}
