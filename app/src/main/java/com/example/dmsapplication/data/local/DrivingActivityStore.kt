// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.data.local

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lưu số liệu nhẹ theo ngày cho màn Phân tích: thời gian giám sát, quãng đường,
 * kết quả AI gần nhất và mục tiêu điểm an toàn. Mỗi tài khoản có khoá riêng.
 */
class DrivingActivityStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class DayActivity(val monitoringSeconds: Long, val distanceMeters: Double)
    data class AiInsight(val text: String, val updatedAt: Long)

    fun addActivity(userId: String, timestamp: Long, monitoringSeconds: Long, distanceMeters: Double) {
        if (userId.isEmpty() || (monitoringSeconds <= 0L && distanceMeters <= 0.0)) return
        val day = dayKey(timestamp)
        val secKey = "${userId}_${day}_sec"
        val distKey = "${userId}_${day}_dist"
        prefs.edit()
            .putLong(secKey, prefs.getLong(secKey, 0L) + monitoringSeconds.coerceAtLeast(0L))
            .putFloat(distKey, (prefs.getFloat(distKey, 0f) + distanceMeters.coerceAtLeast(0.0)).toFloat())
            .apply()
    }

    fun getActivity(userId: String, timestamp: Long): DayActivity {
        val day = dayKey(timestamp)
        return DayActivity(
            monitoringSeconds = prefs.getLong("${userId}_${day}_sec", 0L),
            distanceMeters = prefs.getFloat("${userId}_${day}_dist", 0f).toDouble()
        )
    }

    fun saveAiInsight(userId: String, text: String, updatedAt: Long) {
        prefs.edit()
            .putString("${userId}_ai_text", text)
            .putLong("${userId}_ai_time", updatedAt)
            .apply()
    }

    fun getAiInsight(userId: String): AiInsight? {
        val text = prefs.getString("${userId}_ai_text", null) ?: return null
        return AiInsight(text, prefs.getLong("${userId}_ai_time", 0L))
    }

    fun getGoalScore(userId: String): Int = prefs.getInt("${userId}_goal_score", DEFAULT_GOAL_SCORE)

    fun setGoalScore(userId: String, score: Int) {
        prefs.edit().putInt("${userId}_goal_score", score.coerceIn(50, 100)).apply()
    }

    private fun dayKey(timestamp: Long): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(timestamp))

    companion object {
        private const val PREFS_NAME = "dms_driving_activity"
        const val DEFAULT_GOAL_SCORE = 80
    }
}
