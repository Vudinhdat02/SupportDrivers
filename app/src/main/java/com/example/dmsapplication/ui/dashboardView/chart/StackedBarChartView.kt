// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.dashboardView.chart

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.example.dmsapplication.R
import com.example.dmsapplication.ui.dashboardView.DayStat
import com.example.dmsapplication.ui.dashboardView.dayLabel

/** Cột chồng theo ngày: nhắm mắt, quay đầu, ngáp. Có số trên cột và đánh dấu hôm nay. */
class StackedBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var days: List<DayStat> = emptyList()

    private val drowsyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.color(R.color.danger) }
    private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.color(R.color.warning) }
    private val yawnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.color(R.color.accent_purple) }
    private val todayBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.color(R.color.surface_variant) }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.color(R.color.divider)
        strokeWidth = context.dp(1f)
    }
    private val axisText = context.textPaint(10f, context.color(R.color.text_muted))
    private val labelText = context.textPaint(11f, context.color(R.color.text_muted)).apply {
        textAlign = Paint.Align.CENTER
    }
    private val todayText = context.textPaint(11f, context.color(R.color.brand_primary), bold = true).apply {
        textAlign = Paint.Align.CENTER
    }
    private val valueText = context.textPaint(11f, context.color(R.color.text_primary), bold = true).apply {
        textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()

    var onDayClick: ((DayStat) -> Unit)? = null
    private val todayLabel: String get() = context.getString(R.string.dashboard_tvrangetoday)

    fun setData(days: List<DayStat>) {
        this.days = days
        contentDescription = context.getString(
            R.string.chart_stack_desc,
            days.filter { !it.isFuture }.joinToString { "${context.dayLabel(it)} ${it.total}" }
        )
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, resolveSize(context.dp(180f).toInt(), heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (days.isEmpty()) return
        val left = context.dp(24f)
        val right = width.toFloat()
        val top = context.dp(22f)
        val base = height - context.dp(26f)
        val maxTotal = days.maxOf { it.total }
        val axisMax = maxOf(4, ((maxTotal + 1) / 2) * 2)
        fun h(v: Int) = v / axisMax.toFloat() * (base - top)

        listOf(0, axisMax / 2, axisMax).forEach { v ->
            val y = base - h(v)
            canvas.drawLine(left, y, right, y, gridPaint)
            val t = v.toString()
            canvas.drawText(t, left - context.dp(6f) - axisText.measureText(t), y + context.dp(3.5f), axisText)
        }

        val slot = (right - left) / days.size
        val barW = minOf(context.dp(24f), slot * 0.55f)
        val radius = context.dp(4f)
        days.forEachIndexed { i, day ->
            val cx = left + slot * i + slot / 2
            if (day.isToday) {
                rect.set(cx - slot / 2 + context.dp(2f), context.dp(4f), cx + slot / 2 - context.dp(2f), base + context.dp(22f))
                canvas.drawRoundRect(rect, context.dp(8f), context.dp(8f), todayBg)
            }
            canvas.drawText(if (day.isToday) todayLabel else context.dayLabel(day), cx, height - context.dp(8f),
                if (day.isToday) todayText else labelText)
            if (day.isFuture) {
                canvas.drawText("—", cx, base - context.dp(4f), labelText)
                return@forEachIndexed
            }
            var y = base
            listOf(day.drowsy to drowsyPaint, day.head to headPaint, day.yawn to yawnPaint).forEach { (v, p) ->
                if (v <= 0) return@forEach
                val segH = h(v)
                rect.set(cx - barW / 2, y - segH + context.dp(1f), cx + barW / 2, y)
                canvas.drawRoundRect(rect, radius, radius, p)
                y -= segH
            }
            canvas.drawText(day.total.toString(), cx, y - context.dp(5f), valueText)
        }
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        if (event.action == android.view.MotionEvent.ACTION_UP && days.isNotEmpty()) {
            val left = context.dp(24f)
            val slot = (width - left) / days.size
            val index = ((event.x - left) / slot).toInt()
            days.getOrNull(index)?.takeIf { !it.isFuture }?.let { onDayClick?.invoke(it) }
            performClick()
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}
