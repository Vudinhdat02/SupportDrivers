// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.trips

import com.example.dmsapplication.data.model.DriverStats
import com.example.dmsapplication.data.model.Trip

sealed class TripListItem {
    data class Day(val dayStart: Long) : TripListItem()
    data class TripCard(val trip: Trip, val events: List<DriverStats>) : TripListItem()
}

enum class TripFilter { ALL, WITH_ALERTS, TODAY }

data class TripTotals(val trips: Int = 0, val kilometers: Double = 0.0, val alerts: Int = 0)
