// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.dashboardView

import android.content.Context
import com.example.dmsapplication.R
import java.util.Locale

/** Chuyển các giá trị có cấu trúc của [DashboardCalculator] thành chữ theo ngôn ngữ hiện tại. */

fun Context.dayLabel(day: DayStat): String =
    resources.getStringArray(R.array.dashboard_day_short)[day.dayIndex]

fun Context.penaltyText(bands: SpeedBands, range: DashboardRange): String {
    val total = DashboardCalculator.penaltyPoints(bands)
    if (total == 0) {
        return getString(
            if (range == DashboardRange.TODAY) R.string.dash_penalty_none_today
            else R.string.dash_penalty_none_week
        )
    }
    val parts = buildList {
        if (bands.high > 0) add(getString(R.string.dash_penalty_high, bands.high))
        if (bands.mid > 0) add(getString(R.string.dash_penalty_mid, bands.mid))
        if (bands.low > 0) add(getString(R.string.dash_penalty_low, bands.low))
    }.joinToString(", ")
    return getString(
        if (range == DashboardRange.TODAY) R.string.dash_penalty_today else R.string.dash_penalty_week,
        total, parts
    )
}

fun Context.riskInsightText(summary: RiskSummary?): String {
    if (summary == null) return getString(R.string.dash_risk_none)
    val locale = resources.configuration.locales[0] ?: Locale.getDefault()
    val names = summary.topSlots.map { getString(it.labelRes).lowercase(locale) }
    val joined = if (names.size >= 2) getString(R.string.dash_risk_names_two, names[0], names[1])
    else getString(R.string.dash_risk_names_one, names[0])
    val subject = joined.replaceFirstChar { it.titlecase(locale) }
    val advice = getString(
        when (summary.topSlots.first()) {
            TimeSlot.NIGHT, TimeSlot.EVENING -> R.string.dash_risk_advice_night
            TimeSlot.AFTERNOON -> R.string.dash_risk_advice_afternoon
            TimeSlot.MORNING -> R.string.dash_risk_advice_morning
        }
    )
    return getString(R.string.dash_risk_summary, subject, summary.topErrors, summary.totalErrors) + " " + advice
}
