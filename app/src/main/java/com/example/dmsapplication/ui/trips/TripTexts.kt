// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.trips

import android.content.Context
import androidx.annotation.ColorRes
import com.example.dmsapplication.R
import com.example.dmsapplication.data.model.DriverStats
import com.example.dmsapplication.data.model.Trip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TripTexts {
    private fun time(millis: Long) = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))

    fun day(millis: Long): String = SimpleDateFormat("EEEE, dd/MM", Locale.getDefault()).format(Date(millis))

    fun title(context: Context, trip: Trip): String =
        context.getString(R.string.trip_title, time(trip.startTime), time(trip.endTime.coerceAtLeast(trip.startTime)))

    fun summary(context: Context, trip: Trip): String = context.getString(
        R.string.trip_summary,
        trip.durationMs / 60_000,
        trip.distanceMeters / 1000.0,
        trip.averageSpeedKmh
    )

    fun counts(context: Context, trip: Trip): String = context.getString(
        R.string.trip_counts,
        trip.drowsyCount,
        trip.distractedCount,
        trip.yawnCount,
        trip.harshBrakeCount + trip.harshAccelCount
    )

    fun eventName(context: Context, event: DriverStats): String = context.getString(
        when {
            event.drowsyCount > 0 -> R.string.event_drowsy
            event.headDistractedCount > 0 -> R.string.event_head
            event.harshCount > 0 -> R.string.event_harsh
            else -> R.string.event_yawn
        }
    )

    fun eventDetail(context: Context, event: DriverStats): String =
        context.getString(R.string.trip_event_detail, time(event.timestamp), event.speed)

    @ColorRes
    fun scoreColor(score: Int): Int = when {
        score >= 80 -> R.color.success
        score >= 50 -> R.color.warning
        else -> R.color.danger
    }
}
