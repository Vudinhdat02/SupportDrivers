// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.dashboardView

import com.example.dmsapplication.data.model.DriverStats

import java.util.Calendar
import org.junit.Assert.*
import org.junit.Test
class DashboardCalculatorTest {
    private fun at(y:Int,m:Int,d:Int,h:Int,min:Int=0) = Calendar.getInstance().apply { set(y,m-1,d,h,min,0); set(Calendar.MILLISECOND,0) }.timeInMillis
    @Test fun sample() {
        val now = at(2026,11,14,21,30) // Thứ Bảy
        val s = listOf(
            DriverStats(userId="u", timestamp=at(2026,11,14,21,14), headDistractedCount=1, speed=64f),
            DriverStats(userId="u", timestamp=at(2026,11,14,19,2), drowsyCount=1, speed=42f),
            DriverStats(userId="u", timestamp=at(2026,11,14,14,37), headDistractedCount=1, speed=35f),
            DriverStats(userId="u", timestamp=at(2026,11,14,15,0), yawnCount=1, speed=50f),
            DriverStats(userId="u", timestamp=at(2026,11,13,23,0), drowsyCount=1, speed=70f),
            DriverStats(userId="u", timestamp=at(2026,11,13,2,0), headDistractedCount=2, speed=10f),
            DriverStats(userId="u", timestamp=at(2026,11,8,10,0), drowsyCount=1, speed=10f), // CN tuần trước
        )
        val st = DashboardCalculator.calculate(s, DashboardRange.TODAY, now, 80, { 0L }, { 0.0 })
        assertEquals(89, st.score); assertEquals(89-93, st.scoreDelta)
        assertEquals(3, st.alertCount); assertEquals(1, st.yawnCount)
        assertEquals(7, st.days.size); assertEquals(0, st.days[0].dayIndex); assertTrue(st.days[5].isToday); assertTrue(st.days[6].isFuture)
        assertEquals(0, st.days[6].total) // CN tuần trước KHÔNG nằm ở cột CN
        assertEquals(listOf(0,1,2,0), st.todaySlotErrors); assertEquals(1, st.todayHighSpeedErrors)
        assertEquals(SpeedBands(0,2,1), st.speedBands); assertEquals(11, DashboardCalculator.penaltyPoints(st.speedBands))
        assertEquals(2, st.goalActiveDays); assertEquals(2, st.goalHits)
        val wk = DashboardCalculator.calculate(s, DashboardRange.WEEK, now, 80, { 0L }, { 0.0 })
        assertEquals(91, wk.score); assertNull(wk.scoreDelta); assertEquals(6, wk.alertCount); assertEquals(3, wk.recentEvents.size)
        // Chủ nhật: tuần bắt đầu từ thứ Hai trước đó
        assertEquals(at(2026,11,9,0), DashboardCalculator.startOfWeek(at(2026,11,15,12)))
    }
}
