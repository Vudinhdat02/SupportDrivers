// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.drive

import androidx.camera.core.Preview
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Live state of the current drive. [DriveService] writes it and the screens only read it,
 * so the camera keeps running when the screen is off or another tab is open.
 */
object DriveSession {
    private val running = MutableStateFlow(false)
    private val driverStatus = MutableStateFlow(DriverStatus.STOPPED)
    private val level = MutableStateFlow(0)
    private val speed = MutableStateFlow(0f)
    private val gps = MutableStateFlow(GpsState.OFF)
    private val counters = MutableStateFlow(TripCounters())
    private val startedAt = MutableStateFlow(0L)
    private val face = MutableStateFlow<FaceLandmarkerResult?>(null)
    private val cameraPreview = MutableStateFlow<Preview?>(null)
    private val currentNotice = MutableStateFlow<DriveNotice?>(null)
    private val crashCountdown = MutableStateFlow<Int?>(null)
    private val moving = MutableStateFlow(false)
    private val restStop = MutableStateFlow(false)

    val isRunning: StateFlow<Boolean> = running.asStateFlow()
    val status: StateFlow<DriverStatus> = driverStatus.asStateFlow()
    val alertLevel: StateFlow<Int> = level.asStateFlow()
    val speedKmh: StateFlow<Float> = speed.asStateFlow()
    val gpsState: StateFlow<GpsState> = gps.asStateFlow()
    val tripCounters: StateFlow<TripCounters> = counters.asStateFlow()
    val tripStartedAt: StateFlow<Long> = startedAt.asStateFlow()
    val faceResult: StateFlow<FaceLandmarkerResult?> = face.asStateFlow()
    val preview: StateFlow<Preview?> = cameraPreview.asStateFlow()
    val notice: StateFlow<DriveNotice?> = currentNotice.asStateFlow()
    val crashSecondsLeft: StateFlow<Int?> = crashCountdown.asStateFlow()

    /** While true the screens show buttons but keep them disabled: no touching the phone while driving. */
    val isMoving: StateFlow<Boolean> = moving.asStateFlow()

    /** The driver wants a rest stop; the map opens as soon as the car has stopped. */
    val restStopRequested: StateFlow<Boolean> = restStop.asStateFlow()

    internal fun start(startTime: Long) {
        startedAt.value = startTime
        counters.value = TripCounters()
        running.value = true
    }

    internal fun stop() {
        running.value = false
        driverStatus.value = DriverStatus.STOPPED
        level.value = 0
        speed.value = 0f
        gps.value = GpsState.OFF
        face.value = null
        cameraPreview.value = null
        currentNotice.value = null
        crashCountdown.value = null
        moving.value = false
        restStop.value = false
    }

    internal fun setStatus(value: DriverStatus, alertLevel: Int) {
        driverStatus.value = value
        level.value = alertLevel
    }

    internal fun setSpeed(kmh: Float, state: GpsState, isMoving: Boolean) {
        moving.value = isMoving
        speed.value = kmh
        gps.value = state
    }

    internal fun setCounters(value: TripCounters) { counters.value = value }
    internal fun setFace(value: FaceLandmarkerResult?) { face.value = value }
    internal fun setPreview(value: Preview?) { cameraPreview.value = value }
    internal fun setCrashCountdown(seconds: Int?) { crashCountdown.value = seconds }

    fun showNotice(value: DriveNotice?) { currentNotice.value = value }
    fun requestRestStop(wanted: Boolean) { restStop.value = wanted }
}
