// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import java.io.ByteArrayOutputStream
import java.io.File

/** Turns a camera frame into a small upright JPEG (at most about 300 KB). */
object EventPhoto {
    private const val MAX_SIDE = 640
    private const val MAX_BYTES = 300 * 1024

    fun folder(context: Context): File = File(context.filesDir, "alerts").apply { mkdirs() }

    fun save(context: Context, frame: Bitmap, rotationDegrees: Int, timestamp: Long): String {
        val upright = rotateAndMirror(frame, rotationDegrees)
        val file = File(folder(context), "alert_$timestamp.jpg")
        file.writeBytes(compress(upright))
        return file.absolutePath
    }

    private fun rotateAndMirror(frame: Bitmap, rotationDegrees: Int): Bitmap {
        val scale = MAX_SIDE.toFloat() / maxOf(frame.width, frame.height)
        val matrix = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            postRotate(rotationDegrees.toFloat())
            postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(frame, 0, 0, frame.width, frame.height, matrix, true)
    }

    private fun compress(bitmap: Bitmap): ByteArray {
        var quality = 85
        while (true) {
            val bytes = ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                out.toByteArray()
            }
            if (bytes.size <= MAX_BYTES || quality <= 40) return bytes
            quality -= 15
        }
    }
}
