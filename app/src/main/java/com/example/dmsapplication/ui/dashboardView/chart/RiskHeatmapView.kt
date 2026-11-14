// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.dashboardView.chart

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.example.dmsapplication.R
import com.example.dmsapplication.ui.dashboardView.DayStat
import com.example.dmsapplication.ui.dashboardView.TimeSlot
import com.example.dmsapplication.ui.dashboardView.dayLabel

/** Bản đồ nhiệt: mỗi hàng là một ngày trong tuần, mỗi cột là một khung giờ. */
class RiskHeatmapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var rows: List<DayStat> = emptyList()

    private val emptyColor = context.color(R.color.surface_variant)
    private val hotColor = context.color(R.color.danger)
    private val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val headText = context.textPaint(11f, context.color(R.color.text_muted)).apply {
        textAlign = Paint.Align.CENTER
    }
    private val rowText = context.textPaint(11f, context.color(R.color.text_muted))
    private val todayRowText = context.textPaint(11f, context.color(R.color.brand_primary), bold = true)
    private val cellText = context.textPaint(11f, context.color(R.color.text_secondary), bold = true).apply {
        textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()

    private val rowHeight get() = context.dp(30f)
    private val headerHeight get() = context.dp(20f)

    fun setData(days: List<DayStat>) {
        rows = days.filter { !it.isFuture }
        contentDescription = context.getString(R.string.chart_heatmap_desc)
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = headerHeight + rows.size.coerceAtLeast(1) * rowHeight
        setMeasuredDimension(w, resolveSize(h.toInt(), heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val labelW = context.dp(36f)
        val gap = context.dp(4f)
        val slots = TimeSlot.entries
        val cellW = (width - labelW - gap * (slots.size - 1)) / slots.size
        val max = rows.flatMap { it.slotErrors }.maxOrNull()?.coerceAtLeast(1) ?: 1

        slots.forEachIndexed { c, slot ->
            val cx = labelW + c * (cellW + gap) + cellW / 2
            canvas.drawText(context.getString(slot.labelRes), cx, headerHeight - context.dp(6f), headText)
        }
        rows.forEachIndexed { r, day ->
            val top = headerHeight + r * rowHeight
            val textPaint = if (day.isToday) todayRowText else rowText
            canvas.drawText(context.dayLabel(day), 0f, top + rowHeight / 2 + context.dp(2f), textPaint)
            slots.forEachIndexed { c, slot ->
                val v = day.slotErrors[slot.ordinal]
                val l = labelW + c * (cellW + gap)
                rect.set(l, top + context.dp(2f), l + cellW, top + rowHeight - context.dp(2f))
                val ratio = if (v == 0) 0f else 0.25f + 0.65f * v / max
                cellPaint.color = blend(emptyColor, hotColor, ratio)
                canvas.drawRoundRect(rect, context.dp(6f), context.dp(6f), cellPaint)
                if (v > 0) {
                    cellText.color = if (ratio >= 0.55f) Color.WHITE else context.color(R.color.text_primary)
                    canvas.drawText(v.toString(), rect.centerX(), rect.centerY() + context.dp(4f), cellText)
                }
            }
        }
    }
}
