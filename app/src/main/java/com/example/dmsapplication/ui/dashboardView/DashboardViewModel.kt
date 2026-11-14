// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.dashboardView

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.annotation.StringRes
import com.example.dmsapplication.R
import com.example.dmsapplication.data.local.DrivingActivityStore
import com.example.dmsapplication.data.model.DriverStats
import com.example.dmsapplication.data.remote.DrivingAnalysisRequest
import com.example.dmsapplication.data.remote.LocalServerService
import com.example.dmsapplication.data.repository.StatsRepository
import com.example.dmsapplication.ui.settingView.language.AppLanguage
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = StatsRepository(application)
    private val activityStore = DrivingActivityStore(application)
    private val userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""

    private val range = MutableStateFlow(DashboardRange.TODAY)
    private val refreshTick = MutableStateFlow(0L)

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    data class AiState(
        val items: List<Pair<String, String>>,
        val updatedAt: Long,
        val isLoading: Boolean,
        /** Thông báo cố định (chưa phân tích / lỗi), hiển thị theo ngôn ngữ hiện tại. */
        @StringRes val messageRes: Int? = null
    )

    private val _aiState = MutableStateFlow(loadCachedAi())
    val aiState: StateFlow<AiState> = _aiState.asStateFlow()

    /** Báo lỗi một lần cho Fragment (hiện Toast). */
    val aiErrorEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    init {
        viewModelScope.launch {
            combine(repository.getRecentStatsByUser(userId), range, refreshTick) { stats, r, _ ->
                compute(stats, r)
            }.flowOn(Dispatchers.Default).collect { _uiState.value = it }
        }
    }

    private fun compute(stats: List<DriverStats>, r: DashboardRange): DashboardUiState =
        DashboardCalculator.calculate(
            stats = stats,
            range = r,
            now = System.currentTimeMillis(),
            goalScore = activityStore.getGoalScore(userId),
            monitoringSecondsForDay = { day -> activityStore.getActivity(userId, day).monitoringSeconds },
            distanceMetersForDay = { day -> activityStore.getActivity(userId, day).distanceMeters }
        )

    fun setRange(value: DashboardRange) {
        range.value = value
    }

    /** Đọc lại thời gian giám sát/quãng đường (lưu ngoài Room) khi quay lại màn. */
    fun refresh() {
        refreshTick.value = System.currentTimeMillis()
    }

    fun setGoalScore(score: Int) {
        activityStore.setGoalScore(userId, score)
        refresh()
    }

    fun goalScore(): Int = activityStore.getGoalScore(userId)

    private fun loadCachedAi(): AiState {
        val cached = activityStore.getAiInsight(userId)
        return if (cached == null) {
            AiState(
                items = emptyList(),
                updatedAt = 0L,
                isLoading = false,
                messageRes = R.string.ai_placeholder
            )
        } else {
            AiState(DashboardCalculator.parseAiInsight(cached.text), cached.updatedAt, false)
        }
    }

    fun requestAiAnalysis() {
        if (_aiState.value.isLoading) return
        val state = _uiState.value
        _aiState.value = _aiState.value.copy(isLoading = true)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val request = DrivingAnalysisRequest(
                    dailyScore = state.todayScore,
                    todayErrors = state.todayErrors,
                    morning = state.todaySlotErrors[TimeSlot.MORNING.ordinal],
                    afternoon = state.todaySlotErrors[TimeSlot.AFTERNOON.ordinal],
                    evening = state.todaySlotErrors[TimeSlot.EVENING.ordinal],
                    night = state.todaySlotErrors[TimeSlot.NIGHT.ordinal],
                    highSpeed = state.todayHighSpeedErrors,
                    yawns = state.todayYawns,
                    weeklyAverageScore = state.weeklyAverageScore,
                    language = AppLanguage.current()
                )
                val text = LocalServerService.api.analyzeDriving(request).text.trim()
                val now = System.currentTimeMillis()
                if (text.isEmpty()) {
                    _aiState.value = AiState(emptyList(), now, false, R.string.ai_default_advice)
                    return@launch
                }
                activityStore.saveAiInsight(userId, text, now)
                _aiState.value = AiState(DashboardCalculator.parseAiInsight(text), now, false)
            } catch (e: Exception) {
                android.util.Log.e("DashboardAI", "Lỗi phân tích AI: ${e.message}")
                val previous = _aiState.value
                _aiState.value = if (previous.updatedAt > 0L) {
                    previous.copy(isLoading = false)
                } else {
                    AiState(emptyList(), 0L, false, R.string.ai_offline)
                }
                aiErrorEvents.tryEmit(Unit)
            }
        }
    }
}
