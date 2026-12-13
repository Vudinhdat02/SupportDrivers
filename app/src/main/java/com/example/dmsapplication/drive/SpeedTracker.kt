// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.drive

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import android.os.SystemClock
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

/**
 * Reads GPS once per second and turns it into a smoothed speed.
 * [onUpdate] receives the speed in km/h, the GPS quality and the accepted location (or null).
 */
class SpeedTracker(
    context: Context,
    private val onUpdate: (speedKmh: Float, state: GpsState, location: Location?) -> Unit
) {
    private val client = LocationServices.getFusedLocationProviderClient(context)
    private val recentSpeeds = ArrayDeque<Float>()
    private var previous: Location? = null
    private var tracking = false

    var lastGoodLocation: Location? = null
        private set

    /** The last accepted position if it is recent enough to send to an emergency contact. */
    fun freshLocation(): Location? {
        val location = lastGoodLocation ?: return null
        val ageMs = (SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1_000_000
        return if (ageMs <= FRESH_LOCATION_MS) location else null
    }

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let(::handle)
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (tracking) return
        tracking = true
        onUpdate(0f, GpsState.SEARCHING, null)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
            .setMinUpdateIntervalMillis(500L)
            .build()
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
    }

    fun stop() {
        if (!tracking) return
        tracking = false
        client.removeLocationUpdates(callback)
        recentSpeeds.clear()
        previous = null
    }

    private fun handle(location: Location) {
        if (location.hasAccuracy() && location.accuracy > MAX_ACCURACY_M) {
            recentSpeeds.clear()
            onUpdate(0f, GpsState.WEAK, null)
            return
        }
        lastGoodLocation = location
        var speed = rawSpeedKmh(location)
        val lastSpeed = recentSpeeds.lastOrNull() ?: 0f
        if (lastSpeed < 10f && speed - lastSpeed > MAX_JUMP_KMH) speed = lastSpeed
        if (speed < standingNoiseKmh(location)) speed = 0f
        if (recentSpeeds.size >= SMOOTH_SAMPLES) recentSpeeds.removeFirst()
        recentSpeeds.addLast(speed)
        previous = location
        onUpdate(recentSpeeds.average().toFloat(), GpsState.OK, location)
    }

    private fun rawSpeedKmh(location: Location): Float {
        val gpsSpeedReliable = location.hasSpeed() && location.speed > 0f &&
            (!location.hasSpeedAccuracy() || location.speedAccuracyMetersPerSecond <= MAX_SPEED_ERROR_MPS)
        if (gpsSpeedReliable) return location.speed * 3.6f

        val last = previous ?: return 0f
        val seconds = (location.elapsedRealtimeNanos - last.elapsedRealtimeNanos) / 1_000_000_000f
        return if (seconds > 0f) last.distanceTo(location) / seconds * 3.6f else 0f
    }

    private fun standingNoiseKmh(location: Location): Float {
        val error = if (location.hasSpeedAccuracy()) location.speedAccuracyMetersPerSecond * 3.6f * 2f else 0f
        return maxOf(STANDING_NOISE_KMH, error)
    }

    private companion object {
        const val MAX_ACCURACY_M = 25f
        const val MAX_SPEED_ERROR_MPS = 2f
        const val STANDING_NOISE_KMH = 7f
        const val MAX_JUMP_KMH = 25f
        const val SMOOTH_SAMPLES = 5
        const val FRESH_LOCATION_MS = 5 * 60_000L
    }
}
