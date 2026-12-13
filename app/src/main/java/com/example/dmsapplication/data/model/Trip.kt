// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class Trip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: String = "",
    val startTime: Long = 0L,
    val endTime: Long = 0L,
    val distanceMeters: Double = 0.0,
    val maxSpeedKmh: Float = 0f,
    val drowsyCount: Int = 0,
    val distractedCount: Int = 0,
    val yawnCount: Int = 0,
    val harshBrakeCount: Int = 0,
    val harshAccelCount: Int = 0,
    val score: Int = 100
) {
    val durationMs: Long get() = (endTime - startTime).coerceAtLeast(0L)

    val averageSpeedKmh: Float
        get() {
            val hours = durationMs / 3_600_000.0
            return if (hours > 0) (distanceMeters / 1000.0 / hours).toFloat() else 0f
        }

    val alertCount: Int get() = drowsyCount + distractedCount
}
