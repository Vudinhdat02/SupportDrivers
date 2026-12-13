// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.trips

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.dmsapplication.data.local.AppDatabase
import com.example.dmsapplication.data.model.DriverStats
import com.example.dmsapplication.data.model.Trip
import com.example.dmsapplication.data.repository.StatsRepository
import com.example.dmsapplication.ui.stats.StatsCalculator
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class TripsViewModel(application: Application) : AndroidViewModel(application) {
    private val userId = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    private val repository = StatsRepository(application)
    private val filter = MutableStateFlow(TripFilter.ALL)

    private val trips = AppDatabase.getInstance(application).tripDao().observeTrips(userId)
    private val events = repository.getStatsSince(userId, System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30))

    val items: StateFlow<List<TripListItem>> = combine(trips, events, filter) { tripList, eventList, chosen ->
        buildItems(applyFilter(tripList, chosen), eventList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totals: StateFlow<TripTotals> = combine(trips, filter) { tripList, chosen ->
        val shown = applyFilter(tripList, chosen)
        TripTotals(shown.size, shown.sumOf { it.distanceMeters } / 1000.0, shown.sumOf { it.alertCount })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TripTotals())

    init {
        viewModelScope.launch(Dispatchers.IO) { repository.fetchFromCloud(userId) }
    }

    fun setFilter(value: TripFilter) {
        filter.value = value
    }

    private fun applyFilter(list: List<Trip>, chosen: TripFilter): List<Trip> {
        val today = StatsCalculator.startOfDay(System.currentTimeMillis())
        return when (chosen) {
            TripFilter.ALL -> list
            TripFilter.WITH_ALERTS -> list.filter { it.alertCount > 0 }
            TripFilter.TODAY -> list.filter { it.startTime >= today }
        }
    }

    private fun buildItems(tripList: List<Trip>, eventList: List<DriverStats>): List<TripListItem> {
        val eventsByTrip = eventList.groupBy { it.tripId }
        val result = mutableListOf<TripListItem>()
        var currentDay = -1L
        for (trip in tripList) {
            val day = StatsCalculator.startOfDay(trip.startTime)
            if (day != currentDay) {
                result.add(TripListItem.Day(day))
                currentDay = day
            }
            result.add(TripListItem.TripCard(trip, eventsByTrip[trip.id].orEmpty()))
        }
        return result
    }
}
