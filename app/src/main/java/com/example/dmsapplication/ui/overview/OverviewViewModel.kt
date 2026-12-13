// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.overview

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.dmsapplication.data.local.AppDatabase
import com.example.dmsapplication.data.model.Trip
import com.example.dmsapplication.data.repository.StatsRepository
import com.example.dmsapplication.ui.stats.StatsCalculator
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class TodaySummary(val score: Int = 100, val drowsy: Int = 0, val distracted: Int = 0, val yawns: Int = 0)

class OverviewViewModel(application: Application) : AndroidViewModel(application) {
    private val userId = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    private val startOfToday = StatsCalculator.startOfDay(System.currentTimeMillis())

    val today: StateFlow<TodaySummary> = StatsRepository(application).getStatsSince(userId, startOfToday)
        .map { events ->
            TodaySummary(
                score = StatsCalculator.scoreOf(events),
                drowsy = events.sumOf { it.drowsyCount },
                distracted = events.sumOf { it.headDistractedCount },
                yawns = events.sumOf { it.yawnCount }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodaySummary())

    val lastTrip: StateFlow<Trip?> = AppDatabase.getInstance(application).tripDao().observeLastTrip(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val userName: String = FirebaseAuth.getInstance().currentUser?.displayName.orEmpty()
}
