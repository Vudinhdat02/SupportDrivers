// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ml

import android.content.Context
import androidx.core.content.edit
import com.example.dmsapplication.ml.math.HeadPoseEstimator
import com.google.firebase.auth.FirebaseAuth
import kotlin.math.abs

/**
 * Personal values measured in the 3-step calibration: the straight-ahead head pose and
 * how wide this driver's eyes and mouth open. Stored per account.
 */
class DriverProfile(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("driver_profile", Context.MODE_PRIVATE)
    private val uid get() = FirebaseAuth.getInstance().currentUser?.uid ?: "guest"

    private fun key(name: String) = "${uid}_$name"

    val isCalibrated: Boolean get() = prefs.getBoolean(key("calibrated"), false)
    val baselineYaw: Float get() = prefs.getFloat(key("yaw"), 0f)
    val baselinePitch: Float get() = prefs.getFloat(key("pitch"), 0f)

    // Saved under a new name: lines saved by the earlier rule were too high and are dropped.
    var earThreshold: Float
        get() = prefs.getFloat(key("eye_line"), DEFAULT_EAR_THRESHOLD)
        set(value) = prefs.edit { putFloat(key("eye_line"), value.coerceIn(MIN_EAR_THRESHOLD, MAX_EAR_THRESHOLD)) }

    val marThreshold: Float get() = prefs.getFloat(key("mar_threshold"), DEFAULT_MAR_THRESHOLD)

    fun save(head: HeadPoseEstimator.HeadAngles, openEar: Float, closedEar: Float, yawnMar: Float) {
        prefs.edit {
            putFloat(key("yaw"), head.yaw)
            putFloat(key("pitch"), head.pitch)
            putFloat(key("eye_line"), personalEarThreshold(openEar, closedEar))
            putFloat(key("mar_threshold"), personalMarThreshold(yawnMar))
            putBoolean(key("calibrated"), true)
        }
    }

    fun isHeadTurned(current: HeadPoseEstimator.HeadAngles): Boolean {
        if (!isCalibrated) return false
        return abs(current.yaw - baselineYaw) > YAW_LIMIT || abs(current.pitch - baselinePitch) > PITCH_LIMIT
    }

    companion object {
        const val DEFAULT_EAR_THRESHOLD = 0.16f
        const val MIN_EAR_THRESHOLD = 0.10f
        const val MAX_EAR_THRESHOLD = 0.30f
        private const val DEFAULT_MAR_THRESHOLD = 0.38f
        private const val YAW_LIMIT = 0.20f
        private const val PITCH_LIMIT = 0.25f

        // A blink only half closes the eye on camera, so the alarm line sits closer to the
        // closed value than to the open one. It never goes above the fixed line of the first
        // version: while driving the eyes look down at the road and seem narrower than when the
        // driver looked straight at the phone during calibration, and a higher line would then
        // take open eyes for closed ones and keep the alarm going.
        fun personalEarThreshold(openEar: Float, closedEar: Float): Float {
            if (openEar <= closedEar) return DEFAULT_EAR_THRESHOLD
            val line = closedEar + (openEar - closedEar) * 0.4f
            return line.coerceAtMost(minOf(DEFAULT_EAR_THRESHOLD, openEar * 0.7f)).coerceAtLeast(MIN_EAR_THRESHOLD)
        }

        // Talking or singing opens the mouth to about half of a real yawn.
        fun personalMarThreshold(yawnMar: Float): Float =
            if (yawnMar <= 0f) DEFAULT_MAR_THRESHOLD else (yawnMar * 0.6f).coerceIn(0.25f, 0.6f)
    }
}
