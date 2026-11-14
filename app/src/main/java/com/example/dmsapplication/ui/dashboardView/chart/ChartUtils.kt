// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.dashboardView.chart

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat

internal fun Context.dp(value: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

internal fun Context.sp(value: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

internal fun Context.color(@ColorRes id: Int): Int = ContextCompat.getColor(this, id)

internal fun Context.textPaint(sizeSp: Float, color: Int, bold: Boolean = false): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sp(sizeSp)
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

/** Trộn [top] lên [bottom] theo tỉ lệ [ratio] (0..1). */
internal fun blend(bottom: Int, top: Int, ratio: Float): Int {
    val r = ratio.coerceIn(0f, 1f)
    fun ch(b: Int, t: Int) = (b + (t - b) * r).toInt()
    return Color.rgb(
        ch(Color.red(bottom), Color.red(top)),
        ch(Color.green(bottom), Color.green(top)),
        ch(Color.blue(bottom), Color.blue(top))
    )
}
