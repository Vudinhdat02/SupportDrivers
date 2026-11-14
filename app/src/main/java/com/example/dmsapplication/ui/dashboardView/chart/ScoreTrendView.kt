// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.dashboardView.chart

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import com.example.dmsapplication.R
import kotlin.math.floor

/** Đường xu hướng điểm an toàn 7 ngày (T2..CN), có vạch mục tiêu. */
class ScoreTrendView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var scores: List<Int?> = emptyList()
    private var labels: List<String> = emptyList()
    private var todayIndex = -1
    private var goal = 80

    private val brand = context.color(R.color.brand_primary)
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.color(R.color.divider)
        strokeWidth = context.dp(1f)
    }
    private val goalPaint = Paint(gridPaint).apply {
        pathEffect = DashPathEffect(floatArrayOf(context.dp(4f), context.dp(4f)), 0f)
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = brand
        style = Paint.Style.STROKE
        strokeWidth = context.dp(2.5f)
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val areaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.color(R.color.surface) }
    private val dotStroke = Paint(linePaint).apply { strokeWidth = context.dp(2f) }
    private val brandFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = brand }
    private val axisText = context.textPaint(10f, context.color(R.color.text_muted))
    private val labelText = context.textPaint(11f, context.color(R.color.text_muted)).apply {
        textAlign = Paint.Align.CENTER
    }
    private val todayText = context.textPaint(11f, brand, bold = true).apply { textAlign = Paint.Align.CENTER }
    private val valueText = context.textPaint(12f, context.color(R.color.text_primary), bold = true).apply {
        textAlign = Paint.Align.CENTER
    }

    fun setData(scores: List<Int?>, labels: List<String>, todayIndex: Int, goal: Int) {
        this.scores = scores
        this.labels = labels
        this.todayIndex = todayIndex
        this.goal = goal
        contentDescription = context.getString(
            R.string.chart_trend_desc,
            labels.zip(scores).filter { it.second != null }.joinToString { "${it.first} ${it.second}" }
        )
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, resolveSize(context.dp(150f).toInt(), heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (labels.isEmpty()) return
        val left = context.dp(30f)
        val right = width - context.dp(10f)
        val top = context.dp(22f)
        val bottom = height - context.dp(24f)
        val known = scores.filterNotNull()
        val minScore = minOf(60, (floor((known.minOrNull() ?: 60) / 20.0) * 20).toInt())
        val span = (100 - minScore).coerceAtLeast(20)
        fun y(v: Int) = bottom - (v - minScore) / span.toFloat() * (bottom - top)
        val step = (right - left) / (labels.size - 1).coerceAtLeast(1)
        fun x(i: Int) = left + i * step

        // Lưới và trục
        val ticks = listOf(minScore, minScore + span / 2, 100).distinct()
        ticks.forEach { v ->
            canvas.drawLine(left, y(v), right, y(v), gridPaint)
            val label = v.toString()
            canvas.drawText(label, left - context.dp(6f) - axisText.measureText(label), y(v) + context.dp(3.5f), axisText)
        }
        if (goal in (minScore + 1) until 100) {
            canvas.drawLine(left, y(goal), right, y(goal), goalPaint)
            val txt = context.getString(R.string.chart_goal, goal)
            canvas.drawText(txt, right - axisText.measureText(txt), y(goal) - context.dp(4f), axisText)
        }
        labels.forEachIndexed { i, l ->
            val isToday = i == todayIndex
            canvas.drawText(l, x(i), height - context.dp(6f), if (isToday) todayText else labelText)
        }

        val points = scores.mapIndexedNotNull { i, v -> v?.let { x(i) to y(it) } }
        if (points.isEmpty()) return
        if (points.size > 1) {
            val line = Path().apply {
                moveTo(points[0].first, points[0].second)
                points.drop(1).forEach { lineTo(it.first, it.second) }
            }
            val area = Path(line).apply {
                lineTo(points.last().first, bottom)
                lineTo(points.first().first, bottom)
                close()
            }
            areaPaint.shader = LinearGradient(
                0f, top, 0f, bottom,
                (brand and 0x00FFFFFF) or 0x47000000, brand and 0x00FFFFFF,
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(area, areaPaint)
            canvas.drawPath(line, linePaint)
        }
        val lastIndex = scores.indexOfLast { it != null }
        scores.forEachIndexed { i, v ->
            if (v == null) return@forEachIndexed
            val px = x(i)
            val py = y(v)
            if (i == lastIndex) {
                canvas.drawCircle(px, py, context.dp(5.5f), brandFill)
                canvas.drawText(v.toString(), px, py - context.dp(10f), valueText)
            } else {
                canvas.drawCircle(px, py, context.dp(3f), dotFill)
                canvas.drawCircle(px, py, context.dp(3f), dotStroke)
            }
        }
    }
}
