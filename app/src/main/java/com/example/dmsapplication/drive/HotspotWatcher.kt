// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.drive

import android.location.Location
import com.example.dmsapplication.data.model.DriverStats

/**
 * Finds road sections where the driver was drowsy at least twice before and
 * reports once per trip when the car gets close to one of them.
 */
class HotspotWatcher(pastEvents: List<DriverStats>) {
    class Hotspot(val latitude: Double, val longitude: Double, val events: Int)

    val hotspots: List<Hotspot> = groupNearbyEvents(pastEvents)
    private val alreadyWarned = mutableSetOf<Hotspot>()

    fun hotspotAhead(location: Location): Hotspot? {
        val near = hotspots.firstOrNull { it !in alreadyWarned && distance(location, it) < WARN_DISTANCE_M }
        near?.let { alreadyWarned.add(it) }
        return near
    }

    private fun groupNearbyEvents(events: List<DriverStats>): List<Hotspot> {
        val groups = mutableListOf<MutableList<DriverStats>>()
        for (event in events.filter { it.hasLocation }) {
            val group = groups.firstOrNull { distance(it.first(), event) < SAME_PLACE_M }
            if (group != null) group.add(event) else groups.add(mutableListOf(event))
        }
        return groups
            .filter { it.size >= MIN_EVENTS }
            .map { group ->
                Hotspot(
                    latitude = group.map { it.latitude!! }.average(),
                    longitude = group.map { it.longitude!! }.average(),
                    events = group.size
                )
            }
    }

    private fun distance(a: DriverStats, b: DriverStats): Float =
        metersBetween(a.latitude!!, a.longitude!!, b.latitude!!, b.longitude!!)

    private fun distance(location: Location, spot: Hotspot): Float =
        metersBetween(location.latitude, location.longitude, spot.latitude, spot.longitude)

    private fun metersBetween(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
        val result = FloatArray(1)
        Location.distanceBetween(lat1, lng1, lat2, lng2, result)
        return result[0]
    }

    private companion object {
        const val SAME_PLACE_M = 150f
        const val WARN_DISTANCE_M = 400f
        const val MIN_EVENTS = 2
    }
}
