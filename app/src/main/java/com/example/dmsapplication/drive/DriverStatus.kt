// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.drive

import androidx.annotation.StringRes
import com.example.dmsapplication.R

enum class DriverStatus(@StringRes val label: Int) {
    STOPPED(R.string.status_stopped),
    WAITING_SPEED(R.string.status_waiting_speed),
    AWAKE(R.string.status_awake),
    YAWNING(R.string.status_yawning),
    DISTRACTED(R.string.status_distracted),
    NO_FACE(R.string.status_no_face),
    DROWSY(R.string.status_drowsy);

    val isMonitoring: Boolean get() = this != STOPPED && this != WAITING_SPEED
}

enum class GpsState { OFF, SEARCHING, WEAK, OK }

enum class DriveNotice(@StringRes val message: Int) {
    HOTSPOT_AHEAD(R.string.notice_hotspot),
    TAKE_A_BREAK(R.string.notice_take_break),
    LONG_DRIVE(R.string.notice_long_drive),
    LOW_LIGHT(R.string.notice_low_light),
    ADJUST_PHONE(R.string.notice_adjust_phone),
    VOICE_MISSING(R.string.notice_voice_missing)
}

data class TripCounters(
    val drowsy: Int = 0,
    val distracted: Int = 0,
    val yawns: Int = 0,
    val harshEvents: Int = 0,
    val distanceMeters: Double = 0.0,
    val score: Int = 100
)
