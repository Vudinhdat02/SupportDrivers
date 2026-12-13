// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.stats

import androidx.annotation.StringRes
import com.example.dmsapplication.R
import com.example.dmsapplication.data.model.DriverStats
import java.util.Calendar
import kotlin.math.roundToInt

enum class StatsRange { TODAY, WEEK }

/** Khung giờ dùng cho bản đồ nhiệt và phân tích AI. */
enum class TimeSlot(@StringRes val labelRes: Int) {
    MORNING(R.string.slot_morning), AFTERNOON(R.string.slot_afternoon),
    EVENING(R.string.slot_evening), NIGHT(R.string.slot_night);

    companion object {
        fun ofHour(hour: Int): TimeSlot = when (hour) {
            in 6..11 -> MORNING
            in 12..17 -> AFTERNOON
            in 18..23 -> EVENING
            else -> NIGHT
        }
    }
}

data class DayStat(
    /** 0 = Thứ Hai ... 6 = Chủ nhật; nhãn hiển thị lấy từ string-array dashboard_day_short. */
    val dayIndex: Int,
    val dayStart: Long,
    val isToday: Boolean,
    val isFuture: Boolean,
    val drowsy: Int,
    val head: Int,
    val yawn: Int,
    /** Điểm an toàn của ngày; null nếu ngày chưa tới. */
    val score: Int?,
    /** Có dữ liệu lái xe (bản ghi hoặc thời gian giám sát). */
    val isActive: Boolean,
    /** Số lỗi (nhắm mắt + quay đầu) theo [TimeSlot], đúng thứ tự enum. */
    val slotErrors: List<Int>
) {
    val errors: Int get() = drowsy + head
    val total: Int get() = drowsy + head + yawn
}

data class RiskSummary(val topSlots: List<TimeSlot>, val topErrors: Int, val totalErrors: Int)

data class SpeedBands(val low: Int, val mid: Int, val high: Int) {
    val total: Int get() = low + mid + high
}

data class StatsUiState(
    val range: StatsRange = StatsRange.TODAY,
    val score: Int = 100,
    /** Chênh lệch so với hôm qua (chế độ Hôm nay); null ở chế độ 7 ngày. */
    val scoreDelta: Int? = null,
    val monitoringSeconds: Long = 0L,
    val distanceKm: Double = 0.0,
    val alertCount: Int = 0,
    val yawnCount: Int = 0,
    val goalScore: Int = 80,
    val goalHits: Int = 0,
    val goalActiveDays: Int = 0,
    val days: List<DayStat> = emptyList(),
    val weeklyDrowsy: Int = 0,
    val weeklyHead: Int = 0,
    val weeklyYawn: Int = 0,
    val weeklyAverageScore: Int = 100,
    /** Các khung giờ nhiều lỗi nhất tuần; null nếu tuần chưa có lỗi. */
    val riskSummary: RiskSummary? = null,
    val speedBands: SpeedBands = SpeedBands(0, 0, 0),
    val recentEvents: List<DriverStats> = emptyList(),
    // Dữ liệu cho yêu cầu AI (luôn tính theo hôm nay)
    val todayScore: Int = 100,
    val todayErrors: Int = 0,
    val todaySlotErrors: List<Int> = listOf(0, 0, 0, 0),
    val todayHighSpeedErrors: Int = 0,
    val todayYawns: Int = 0
)

/**
 * Toàn bộ phép tính của màn Thống kê, tách khỏi phần giao diện.
 * Cách tính điểm: mỗi lỗi (nhắm mắt/quay đầu) trừ 5 điểm khi
 * tốc độ >= 60 km/h, 3 điểm khi >= 30 km/h, 1 điểm khi thấp hơn; phanh gấp hoặc tăng tốc gắt
 * trừ 2 điểm. Ngáp không trừ điểm.
 */
object StatsCalculator {
    private const val DAY_MS = 86_400_000L
    const val HARSH_PENALTY = 2

    fun penaltyFor(stat: DriverStats): Int {
        val errors = stat.drowsyCount + stat.headDistractedCount
        val speedPenalty = when {
            stat.speed >= 60f -> 5
            stat.speed >= 30f -> 3
            else -> 1
        }
        return errors * speedPenalty + stat.harshCount * HARSH_PENALTY
    }

    fun scoreOf(records: List<DriverStats>): Int =
        (100 - records.sumOf { penaltyFor(it) }).coerceIn(0, 100)

    fun startOfDay(timestamp: Long): Long = Calendar.getInstance().apply {
        timeInMillis = timestamp
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Thứ Hai của tuần chứa [now]. */
    fun startOfWeek(now: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = startOfDay(now) }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val offset = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
        cal.add(Calendar.DAY_OF_YEAR, -offset)
        return cal.timeInMillis
    }

    private fun addDays(dayStart: Long, days: Int): Long = Calendar.getInstance().apply {
        timeInMillis = dayStart
        add(Calendar.DAY_OF_YEAR, days)
    }.timeInMillis

    private fun hourOf(timestamp: Long): Int =
        Calendar.getInstance().apply { timeInMillis = timestamp }.get(Calendar.HOUR_OF_DAY)

    fun calculate(
        stats: List<DriverStats>,
        range: StatsRange,
        now: Long,
        goalScore: Int,
        monitoringSecondsForDay: (Long) -> Long,
        distanceMetersForDay: (Long) -> Double
    ): StatsUiState {
        val today = startOfDay(now)
        val weekStart = startOfWeek(now)
        fun recordsOfDay(dayStart: Long): List<DriverStats> {
            val end = addDays(dayStart, 1)
            return stats.filter { it.timestamp >= dayStart && it.timestamp < end }
        }

        val days = (0 until 7).map { index ->
            val dayStart = addDays(weekStart, index)
            val isFuture = dayStart > today
            val records = if (isFuture) emptyList() else recordsOfDay(dayStart)
            val slots = MutableList(TimeSlot.entries.size) { 0 }
            records.forEach { r ->
                val e = r.drowsyCount + r.headDistractedCount
                if (e > 0) slots[TimeSlot.ofHour(hourOf(r.timestamp)).ordinal] += e
            }
            DayStat(
                dayIndex = index,
                dayStart = dayStart,
                isToday = dayStart == today,
                isFuture = isFuture,
                drowsy = records.sumOf { it.drowsyCount },
                head = records.sumOf { it.headDistractedCount },
                yawn = records.sumOf { it.yawnCount },
                score = if (isFuture) null else scoreOf(records),
                isActive = !isFuture && (records.isNotEmpty() || monitoringSecondsForDay(dayStart) > 0L),
                slotErrors = slots
            )
        }
        val elapsedDays = days.filter { !it.isFuture }
        val activeDays = elapsedDays.filter { it.isActive }
        val weeklyAverage = if (activeDays.isEmpty()) 100
        else activeDays.map { it.score ?: 100 }.average().roundToInt()

        val todayRecords = recordsOfDay(today)
        val yesterdayRecords = recordsOfDay(addDays(today, -1))
        val todayScore = scoreOf(todayRecords)
        val todaySlots = MutableList(TimeSlot.entries.size) { 0 }
        todayRecords.forEach { r ->
            val e = r.drowsyCount + r.headDistractedCount
            if (e > 0) todaySlots[TimeSlot.ofHour(hourOf(r.timestamp)).ordinal] += e
        }

        val rangeRecords = when (range) {
            StatsRange.TODAY -> todayRecords
            StatsRange.WEEK -> stats.filter { it.timestamp >= weekStart && it.timestamp < addDays(today, 1) }
        }
        val rangeDays = when (range) {
            StatsRange.TODAY -> listOf(today)
            StatsRange.WEEK -> elapsedDays.map { it.dayStart }
        }

        val score = if (range == StatsRange.TODAY) todayScore else weeklyAverage
        val scoreDelta = if (range == StatsRange.TODAY && yesterdayRecords.isNotEmpty() ||
            range == StatsRange.TODAY && monitoringSecondsForDay(addDays(today, -1)) > 0L
        ) todayScore - scoreOf(yesterdayRecords) else null

        return StatsUiState(
            range = range,
            score = score,
            scoreDelta = scoreDelta,
            monitoringSeconds = rangeDays.sumOf { monitoringSecondsForDay(it) },
            distanceKm = rangeDays.sumOf { distanceMetersForDay(it) } / 1000.0,
            alertCount = rangeRecords.sumOf { it.drowsyCount + it.headDistractedCount },
            yawnCount = rangeRecords.sumOf { it.yawnCount },
            goalScore = goalScore,
            goalHits = activeDays.count { (it.score ?: 0) >= goalScore },
            goalActiveDays = activeDays.size,
            days = days,
            weeklyDrowsy = days.sumOf { it.drowsy },
            weeklyHead = days.sumOf { it.head },
            weeklyYawn = days.sumOf { it.yawn },
            weeklyAverageScore = weeklyAverage,
            riskSummary = riskSummary(days),
            speedBands = speedBands(rangeRecords),
            recentEvents = rangeRecords
                .filter { it.drowsyCount > 0 || it.headDistractedCount > 0 }
                .sortedByDescending { it.timestamp }
                .take(3),
            todayScore = todayScore,
            todayErrors = todayRecords.sumOf { it.drowsyCount + it.headDistractedCount },
            todaySlotErrors = todaySlots,
            todayHighSpeedErrors = todayRecords.filter { it.speed >= 60f }
                .sumOf { it.drowsyCount + it.headDistractedCount },
            todayYawns = todayRecords.sumOf { it.yawnCount }
        )
    }

    fun speedBands(records: List<DriverStats>): SpeedBands {
        var low = 0
        var mid = 0
        var high = 0
        records.forEach { r ->
            val e = r.drowsyCount + r.headDistractedCount
            when {
                e <= 0 -> Unit
                r.speed >= 60f -> high += e
                r.speed >= 30f -> mid += e
                else -> low += e
            }
        }
        return SpeedBands(low, mid, high)
    }

    /** Tổng điểm bị trừ theo các dải tốc độ. */
    fun penaltyPoints(bands: SpeedBands): Int = bands.low + bands.mid * 3 + bands.high * 5

    fun riskSummary(days: List<DayStat>): RiskSummary? {
        val slotTotals = TimeSlot.entries.map { slot -> days.sumOf { it.slotErrors[slot.ordinal] } }
        val total = slotTotals.sum()
        if (total == 0) return null
        val top = TimeSlot.entries.sortedByDescending { slotTotals[it.ordinal] }
            .filter { slotTotals[it.ordinal] > 0 }
            .take(2)
        return RiskSummary(top, top.sumOf { slotTotals[it.ordinal] }, total)
    }
    /** Tách câu trả lời AI dạng "Nhãn: nội dung" thành từng ý. */
    fun parseAiInsight(text: String): List<Pair<String, String>> {
        val items = text.lines()
            .map { it.trim().trimStart('-', '•', '*', ' ') }
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
                val idx = line.indexOf(':')
                if (idx in 1..24) line.substring(0, idx).trim() to line.substring(idx + 1).trim() else null
            }
            .filter { it.second.isNotEmpty() }
        return if (items.isNotEmpty()) items.take(3) else listOf("" to text.trim())
    }
}
