// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.drive

import android.content.Context
import android.location.Location
import android.os.SystemClock
import com.example.dmsapplication.data.local.AppDatabase
import com.example.dmsapplication.data.local.DrivingActivityStore
import com.example.dmsapplication.data.model.DriverStats
import com.example.dmsapplication.data.model.Trip
import com.example.dmsapplication.ui.stats.StatsCalculator

/** Adds up one trip: distance, top speed, every event and the resulting safety score. */
class TripRecorder(context: Context, private val userId: String) {
    private val tripDao = AppDatabase.getInstance(context).tripDao()
    private val activityStore = DrivingActivityStore(context)

    var trip = Trip(userId = userId)
        private set

    private var lastPoint: Location? = null
    private var monitoringSince = 0L
    private var unsavedMonitoringMs = 0L
    private var unsavedMeters = 0.0
    private var penalty = 0

    val counters: TripCounters
        get() = TripCounters(
            drowsy = trip.drowsyCount,
            distracted = trip.distractedCount,
            yawns = trip.yawnCount,
            harshEvents = trip.harshBrakeCount + trip.harshAccelCount,
            distanceMeters = trip.distanceMeters,
            score = trip.score
        )

    suspend fun begin(startTime: Long) {
        // The end time is set from the start, so a trip cut short by the app being killed
        // still shows up as finished.
        trip = Trip(userId = userId, startTime = startTime, endTime = startTime)
        trip = trip.copy(id = tripDao.insert(trip))
    }

    fun addLocation(location: Location, speedKmh: Float) {
        lastPoint?.let { previous ->
            val meters = previous.distanceTo(location).toDouble()
            if (speedKmh > 0f && meters < MAX_JUMP_M) {
                trip = trip.copy(distanceMeters = trip.distanceMeters + meters)
                unsavedMeters += meters
            }
        }
        lastPoint = location
        if (speedKmh > trip.maxSpeedKmh) trip = trip.copy(maxSpeedKmh = speedKmh)
    }

    fun setMonitoring(active: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (monitoringSince > 0L) unsavedMonitoringMs += now - monitoringSince
        monitoringSince = if (active) now else 0L
    }

    fun addEvent(event: DriverStats) {
        penalty += StatsCalculator.penaltyFor(event)
        trip = trip.copy(
            drowsyCount = trip.drowsyCount + event.drowsyCount,
            distractedCount = trip.distractedCount + event.headDistractedCount,
            yawnCount = trip.yawnCount + event.yawnCount,
            score = (100 - penalty).coerceIn(0, 100)
        )
    }

    /** Only splits the counter; the points are taken off when the event itself is added. */
    fun addHarshMove(braking: Boolean) {
        trip = trip.copy(
            harshBrakeCount = trip.harshBrakeCount + if (braking) 1 else 0,
            harshAccelCount = trip.harshAccelCount + if (braking) 0 else 1
        )
    }

    /** Saves the trip at the end of a drive, or drops it when nothing happened in it. */
    suspend fun finish(endTime: Long) {
        val nothingHappened = endTime - trip.startTime < MIN_TRIP_MS && trip.distanceMeters == 0.0 &&
            trip.drowsyCount + trip.distractedCount + trip.yawnCount + trip.harshBrakeCount + trip.harshAccelCount == 0
        if (nothingHappened && trip.id > 0) {
            setMonitoring(false)
            tripDao.delete(trip)
        } else {
            save(endTime)
        }
    }

    /** Saves progress so a trip survives the app being killed. */
    suspend fun save(endTime: Long) {
        setMonitoring(monitoringSince > 0L)
        activityStore.addActivity(userId, endTime, unsavedMonitoringMs / 1000L, unsavedMeters)
        unsavedMonitoringMs %= 1000L
        unsavedMeters = 0.0
        trip = trip.copy(endTime = endTime)
        if (trip.id > 0) tripDao.update(trip)
    }

    private companion object {
        const val MAX_JUMP_M = 500f
        const val MIN_TRIP_MS = 60_000L
    }
}
