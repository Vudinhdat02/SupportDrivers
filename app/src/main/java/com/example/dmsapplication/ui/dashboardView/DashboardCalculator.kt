// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.dashboardView

import com.example.dmsapplication.data.model.DriverStats
import java.util.Calendar
import kotlin.math.roundToInt

enum class DashboardRange { TODAY, WEEK }

/** Khung giờ dùng cho bản đồ nhiệt và phân tích AI. */
enum class TimeSlot(val label: String) {
    MORNING("Sáng"), AFTERNOON("Chiều"), EVENING("Tối"), NIGHT("Đêm");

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
    val label: String,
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

data class SpeedBands(val low: Int, val mid: Int, val high: Int) {
    val total: Int get() = low + mid + high
}

data class DashboardUiState(
    val range: DashboardRange = DashboardRange.TODAY,
    val score: Int = 100,
    /** Chênh lệch so với hôm qua (chế độ Hôm nay); null ở chế độ 7 ngày. */
    val scoreDelta: Int? = null,
    val penaltyText: String = "",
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
    val riskInsight: String = "",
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
 * Toàn bộ phép tính của màn Phân tích, tách khỏi Android để dễ kiểm thử.
 * Cách tính điểm giữ nguyên như bản cũ: mỗi lỗi (nhắm mắt/quay đầu) trừ 5 điểm khi
 * tốc độ >= 60 km/h, 3 điểm khi >= 30 km/h, 1 điểm khi thấp hơn. Ngáp không trừ điểm.
 */
object DashboardCalculator {
    private val DAY_LABELS = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
    private const val DAY_MS = 86_400_000L

    fun penaltyFor(stat: DriverStats): Int {
        val errors = stat.drowsyCount + stat.headDistractedCount
        if (errors <= 0) return 0
        return errors * when {
            stat.speed >= 60f -> 5
            stat.speed >= 30f -> 3
            else -> 1
        }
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
        range: DashboardRange,
        now: Long,
        goalScore: Int,
        monitoringSecondsForDay: (Long) -> Long,
        distanceMetersForDay: (Long) -> Double
    ): DashboardUiState {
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
                label = DAY_LABELS[index],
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
            DashboardRange.TODAY -> todayRecords
            DashboardRange.WEEK -> stats.filter { it.timestamp >= weekStart && it.timestamp < addDays(today, 1) }
        }
        val rangeDays = when (range) {
            DashboardRange.TODAY -> listOf(today)
            DashboardRange.WEEK -> elapsedDays.map { it.dayStart }
        }

        val score = if (range == DashboardRange.TODAY) todayScore else weeklyAverage
        val scoreDelta = if (range == DashboardRange.TODAY && yesterdayRecords.isNotEmpty() ||
            range == DashboardRange.TODAY && monitoringSecondsForDay(addDays(today, -1)) > 0L
        ) todayScore - scoreOf(yesterdayRecords) else null

        return DashboardUiState(
            range = range,
            score = score,
            scoreDelta = scoreDelta,
            penaltyText = penaltyText(rangeRecords, range),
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
            riskInsight = riskInsight(days),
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

    fun penaltyText(records: List<DriverStats>, range: DashboardRange): String {
        val bands = speedBands(records)
        val total = bands.low + bands.mid * 3 + bands.high * 5
        if (total == 0) {
            return if (range == DashboardRange.TODAY) "Hôm nay chưa bị trừ điểm nào. Giữ vững nhé!"
            else "Tuần này chưa bị trừ điểm nào."
        }
        val parts = buildList {
            if (bands.high > 0) add("${bands.high} lỗi ở trên 60 km/h")
            if (bands.mid > 0) add("${bands.mid} lỗi ở 30–60 km/h")
            if (bands.low > 0) add("${bands.low} lỗi dưới 30 km/h")
        }
        return if (range == DashboardRange.TODAY) "Bị trừ $total điểm: ${parts.joinToString(", ")}."
        else "Tổng trừ $total điểm trong tuần: ${parts.joinToString(", ")}."
    }

    fun riskInsight(days: List<DayStat>): String {
        val slotTotals = TimeSlot.entries.map { slot -> days.sumOf { it.slotErrors[slot.ordinal] } }
        val total = slotTotals.sum()
        if (total == 0) return "Tuần này chưa có lỗi nào. Giữ vững phong độ nhé!"
        val ranked = TimeSlot.entries.sortedByDescending { slotTotals[it.ordinal] }
            .filter { slotTotals[it.ordinal] > 0 }
        val top = ranked.take(2)
        val topSum = top.sumOf { slotTotals[it.ordinal] }
        val names = "Buổi " + top.joinToString(" và ") { it.label.lowercase() }
        val advice = when (top.first()) {
            TimeSlot.NIGHT, TimeSlot.EVENING -> " Hạn chế lái sau 22h."
            TimeSlot.AFTERNOON -> " Nên nghỉ ngắn sau bữa trưa trước khi lái."
            TimeSlot.MORNING -> " Hãy ngủ đủ giấc trước khi lái buổi sáng."
        }
        return "$names chiếm $topSum/$total lỗi tuần này.$advice"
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
