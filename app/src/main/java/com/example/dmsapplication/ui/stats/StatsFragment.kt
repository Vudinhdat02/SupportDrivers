// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.stats

import android.animation.ValueAnimator
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.example.dmsapplication.R
import com.example.dmsapplication.data.model.DriverStats
import com.example.dmsapplication.databinding.FragmentDashboardBinding
import com.example.dmsapplication.ui.stats.chart.appTypeface
import com.example.dmsapplication.ui.account.language.AppLanguage
import com.example.dmsapplication.ui.HomeActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class StatsFragment : Fragment() {
    private val viewModel: StatsViewModel by viewModels {
        StatsViewModelFactory(requireActivity().application)
    }
    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    private var displayedScore = -1
    private var scoreAnimator: ValueAnimator? = null
    private var lastAiUpdate = -1L

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.tvDashboardDate.text = formatToday()
        binding.speedBar.outlineProvider = ViewOutlineProvider.BACKGROUND
        binding.speedBar.clipToOutline = true

        binding.tvRangeToday.setOnClickListener { viewModel.setRange(StatsRange.TODAY) }
        binding.tvRangeWeek.setOnClickListener { viewModel.setRange(StatsRange.WEEK) }
        binding.btnRequestAi.setOnClickListener { viewModel.requestAiAnalysis() }
        binding.tvSeeHistory.setOnClickListener { openHistory() }
        binding.btnSetGoal.setOnClickListener { showGoalDialog() }
        binding.cardGoal.setOnClickListener { showGoalDialog() }
        binding.btnShareReport.setOnClickListener { shareReport() }
        binding.chartStack.onDayClick = { day -> showDayDetail(day) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { render(it) } }
                launch { viewModel.aiState.collect { renderAi(it) } }
                launch {
                    viewModel.aiErrorEvents.collect {
                        Toast.makeText(requireContext(), R.string.dash_ai_error, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        val b = _binding ?: return
        if (!hidden) {
            b.tvDashboardDate.text = formatToday()
            viewModel.refresh()
        }
    }

    // ---------------------------------------------------------------- render

    private fun render(state: StatsUiState) {
        val ctx = requireContext()
        val isToday = state.range == StatsRange.TODAY

        // Bộ chọn khoảng thời gian
        styleSegment(binding.tvRangeToday, isToday)
        styleSegment(binding.tvRangeWeek, !isToday)

        // Điểm an toàn
        val (statusText, fg, bg) = when {
            state.score >= 80 -> Triple(R.string.dash_status_good, R.color.success, R.color.success_container)
            state.score >= 50 -> Triple(R.string.dash_status_warn, R.color.warning, R.color.warning_container)
            else -> Triple(R.string.dash_status_danger, R.color.danger, R.color.danger_container)
        }
        val fgColor = color(fg)
        binding.tvScoreLabel.setText(if (isToday) R.string.dashboard_tvscorelabel else R.string.dash_score_week)
        binding.tvScoreChip.setText(statusText)
        binding.tvScoreChip.setTextColor(fgColor)
        binding.tvScoreChip.backgroundTintList = ColorStateList.valueOf(color(bg))
        binding.tvSafetyScore.setTextColor(fgColor)
        binding.progressScore.setIndicatorColor(fgColor)
        binding.progressScore.trackColor = color(bg)
        animateScore(state.score)

        val delta = state.scoreDelta
        if (delta == null) {
            binding.tvScoreDelta.visibility = View.GONE
        } else {
            binding.tvScoreDelta.visibility = View.VISIBLE
            binding.tvScoreDelta.text = when {
                delta > 0 -> getString(R.string.dash_delta_up, delta)
                delta < 0 -> getString(R.string.dash_delta_down, abs(delta))
                else -> getString(R.string.dash_delta_same)
            }
            binding.tvScoreDelta.setTextColor(
                color(if (delta >= 0) R.color.success else R.color.danger)
            )
        }
        binding.tvPenalty.text = ctx.penaltyText(state.speedBands, state.range)

        binding.tvKpiTime.text = formatDuration(state.monitoringSeconds)
        binding.tvKpiDistance.text = formatDistance(state.distanceKm)
        binding.tvKpiAlerts.text = "${state.alertCount} + ${state.yawnCount}"

        // Mục tiêu tuần
        binding.tvGoalText.text = if (state.goalActiveDays == 0) {
            getString(R.string.dash_goal_none, state.goalScore)
        } else {
            getString(R.string.dash_goal_progress, state.goalHits, state.goalActiveDays, state.goalScore)
        }
        renderGoalDots(state)

        // Xu hướng
        val todayIndex = state.days.indexOfFirst { it.isToday }
        binding.tvTrendAvg.text = getString(R.string.dash_trend_avg, state.weeklyAverageScore)
        binding.chartTrend.setData(
            scores = state.days.map { day -> day.score?.takeIf { day.isActive || day.isToday } },
            labels = state.days.map { ctx.dayLabel(it) },
            todayIndex = todayIndex,
            goal = state.goalScore
        )

        // Cột chồng
        binding.chartStack.setData(state.days)
        binding.tvStackTotal.text = getString(R.string.dash_stack_total, state.weeklyDrowsy + state.weeklyHead + state.weeklyYawn)
        binding.tvLegendDrowsy.text = getString(R.string.dash_legend_drowsy, state.weeklyDrowsy)
        binding.tvLegendHead.text = getString(R.string.dash_legend_head, state.weeklyHead)
        binding.tvLegendYawn.text = getString(R.string.dash_legend_yawn, state.weeklyYawn)

        // Bản đồ nhiệt
        binding.chartHeatmap.setData(state.days)
        binding.tvRiskInsight.text = ctx.riskInsightText(state.riskSummary)

        // Tốc độ
        val bands = state.speedBands
        binding.tvSpeedRange.setText(if (isToday) R.string.dashboard_tvrangetoday else R.string.dashboard_tvrangeweek)
        binding.tvSpeedLow.text = bands.low.toString()
        binding.tvSpeedMid.text = bands.mid.toString()
        binding.tvSpeedHigh.text = bands.high.toString()
        setWeight(binding.speedLowBar, bands.low, bands.total)
        setWeight(binding.speedMidBar, bands.mid, bands.total)
        setWeight(binding.speedHighBar, bands.high, bands.total)

        // Sự kiện gần nhất
        renderEvents(state.recentEvents, isToday)
    }

    private fun styleSegment(view: TextView, selected: Boolean) {
        view.setBackgroundResource(if (selected) R.drawable.bg_dash_segment_selected else 0)
        view.setTextColor(color(if (selected) R.color.text_primary else R.color.text_secondary))
        view.typeface = requireContext().appTypeface(bold = selected)
    }

    private fun animateScore(target: Int) {
        if (target == displayedScore) return
        val from = if (displayedScore < 0) 0 else displayedScore
        displayedScore = target
        scoreAnimator?.cancel()
        scoreAnimator = ValueAnimator.ofInt(from, target).apply {
            duration = if (from == 0) 1200L else 500L
            addUpdateListener { anim ->
                val v = anim.animatedValue as Int
                _binding?.tvSafetyScore?.text = v.toString()
                _binding?.progressScore?.progress = v
            }
            start()
        }
    }

    private fun renderGoalDots(state: StatsUiState) {
        val container = binding.goalDots
        container.removeAllViews()
        val size = dpInt(32f)
        state.days.forEach { day ->
            val dot = TextView(requireContext()).apply {
                text = context.dayLabel(day)
                textSize = 11f
                gravity = Gravity.CENTER
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setBackgroundResource(R.drawable.bg_dash_dot)
                val (bg, fg) = when {
                    day.isFuture || !day.isActive -> R.color.surface_variant to R.color.text_muted
                    (day.score ?: 0) >= state.goalScore -> R.color.success to R.color.on_primary
                    else -> R.color.warning_container to R.color.warning
                }
                backgroundTintList = ColorStateList.valueOf(color(bg))
                setTextColor(color(fg))
                if (day.isToday) {
                    foreground = ContextCompat.getDrawable(context, R.drawable.bg_dash_today_ring)
                }
            }
            // Each day gets an equal share of the row so the seven dots spread from edge to edge.
            val cell = FrameLayout(requireContext())
            cell.addView(dot, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
            container.addView(cell, LinearLayout.LayoutParams(0, size, 1f))
        }
    }

    private fun renderAi(state: StatsViewModel.AiState) {
        binding.btnRequestAi.isEnabled = !state.isLoading
        binding.btnRequestAi.text = when {
            state.isLoading -> getString(R.string.dash_ai_loading)
            state.updatedAt > 0L -> getString(R.string.dash_ai_again)
            else -> getString(R.string.dashboard_btnrequestai)
        }
        binding.tvAiUpdated.text = if (state.updatedAt > 0L) {
            getString(
                R.string.dash_ai_updated,
                SimpleDateFormat(
                    if (isSameDay(state.updatedAt)) "HH:mm" else "HH:mm dd/MM",
                    Locale.getDefault()
                ).format(Date(state.updatedAt))
            )
        } else ""
        if (state.isLoading) return

        val container = binding.aiItemsContainer
        container.removeAllViews()
        val palette = listOf(
            R.color.warning_container to R.color.warning,
            R.color.danger_container to R.color.danger,
            R.color.success_container to R.color.success
        )
        val inflater = LayoutInflater.from(requireContext())
        val items = state.messageRes?.let { listOf("" to getString(it)) } ?: state.items
        items.forEachIndexed { i, (label, text) ->
            val row = inflater.inflate(R.layout.item_dashboard_ai, container, false)
            val index = row.findViewById<TextView>(R.id.tvAiIndex)
            val body = row.findViewById<TextView>(R.id.tvAiText)
            if (label.isEmpty()) {
                index.visibility = View.GONE
                (body.layoutParams as ViewGroup.MarginLayoutParams).marginStart = 0
                body.text = text
            } else {
                val (bg, fg) = palette[i % palette.size]
                index.text = (i + 1).toString()
                index.backgroundTintList = ColorStateList.valueOf(color(bg))
                index.setTextColor(color(fg))
                body.text = android.text.SpannableStringBuilder().apply {
                    append("$label: ", android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0)
                    append(text)
                }
            }
            container.addView(row)
        }
        if (lastAiUpdate >= 0L && state.updatedAt != lastAiUpdate) {
            container.alpha = 0f
            container.animate().alpha(1f).setDuration(400L).start()
        }
        lastAiUpdate = state.updatedAt
    }

    private fun renderEvents(events: List<DriverStats>, isToday: Boolean) {
        val container = binding.eventsContainer
        container.removeAllViews()
        binding.tvEventsEmpty.visibility = if (events.isEmpty()) View.VISIBLE else View.GONE
        binding.tvEventsEmpty.setText(if (isToday) R.string.dash_events_none_today else R.string.dash_events_none_week)
        val inflater = LayoutInflater.from(requireContext())
        val timeFormat = SimpleDateFormat(if (isToday) "HH:mm" else "HH:mm · dd/MM", Locale.getDefault())
        events.forEachIndexed { i, item ->
            val row = inflater.inflate(R.layout.item_dashboard_event, container, false)
            if (i > 0) {
                container.addView(View(requireContext()).apply {
                    setBackgroundColor(color(R.color.divider))
                }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpInt(1f)))
            }
            val type = when {
                item.drowsyCount > 0 && item.headDistractedCount > 0 -> R.string.event_drowsy_and_head
                item.drowsyCount > 0 -> R.string.event_drowsy
                else -> R.string.event_head
            }
            row.findViewById<TextView>(R.id.tvEventType).setText(type)
            row.findViewById<TextView>(R.id.tvEventMeta).text =
                "${timeFormat.format(Date(item.timestamp))} · ${String.format(Locale.US, "%.0f", item.speed)} km/h"
            val penalty = StatsCalculator.penaltyFor(item)
            row.findViewById<TextView>(R.id.tvEventPenalty).apply {
                text = "−$penalty"
                setTextColor(color(if (penalty >= 5) R.color.danger else R.color.warning))
            }
            loadThumb(row.findViewById(R.id.imgEventThumb), item)
            row.setOnClickListener { openHistory() }
            container.addView(row)
        }
    }

    private fun loadThumb(image: ImageView, item: DriverStats) {
        Glide.with(this).clear(image)
        image.setImageResource(R.drawable.ic_person)
        when {
            item.cloudImageUrl.contains("/api/images/") -> {
                val user = FirebaseAuth.getInstance().currentUser ?: return
                user.getIdToken(false).addOnSuccessListener { result ->
                    val token = result.token ?: return@addOnSuccessListener
                    if (_binding == null || !image.isAttachedToWindow) return@addOnSuccessListener
                    val url = GlideUrl(
                        item.cloudImageUrl,
                        LazyHeaders.Builder().addHeader("Authorization", "Bearer $token").build()
                    )
                    Glide.with(this).load(url).centerCrop().error(R.drawable.ic_person).into(image)
                }
            }
            item.cloudImageUrl.isNotEmpty() ->
                Glide.with(this).load(item.cloudImageUrl).centerCrop().error(R.drawable.ic_person).into(image)
            item.localImagePath.isNotEmpty() ->
                Glide.with(this).load(File(item.localImagePath)).centerCrop().error(R.drawable.ic_person).into(image)
        }
    }

    // --------------------------------------------------------------- actions

    private fun openHistory() {
        (activity as? HomeActivity)?.selectTab(R.id.nav_trips)
    }

    private fun showDayDetail(day: DayStat) {
        val score = day.score?.let { getString(R.string.dash_points, it) } ?: getString(R.string.dash_no_score)
        Toast.makeText(
            requireContext(),
            getString(R.string.dash_day_detail, requireContext().dayLabel(day), score, day.drowsy, day.head, day.yawn),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun showGoalDialog() {
        val options = intArrayOf(70, 75, 80, 85, 90, 95)
        val current = options.indexOf(viewModel.goalScore()).coerceAtLeast(0)
        var selected = current
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.dash_goal_title)
            .setSingleChoiceItems(options.map { getString(R.string.dash_points, it) }.toTypedArray(), current) { _, which ->
                selected = which
            }
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.common_save) { _, _ ->
                viewModel.setGoalScore(options[selected])
                Toast.makeText(requireContext(), getString(R.string.dash_goal_set, options[selected]), Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    /** Chụp toàn bộ màn Phân tích thành ảnh PNG rồi mở bảng chia sẻ của Android. */
    private fun shareReport() {
        val content = binding.dashboardContent
        if (content.width == 0 || content.height == 0) return
        binding.actionsRow.visibility = View.INVISIBLE
        val bitmap = try {
            Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888).also {
                content.draw(Canvas(it))
            }
        } catch (e: OutOfMemoryError) {
            null
        } finally {
            binding.actionsRow.visibility = View.VISIBLE
        }
        if (bitmap == null) {
            Toast.makeText(requireContext(), R.string.dash_share_failed, Toast.LENGTH_SHORT).show()
            return
        }
        val context = requireContext().applicationContext
        val shareText = getString(R.string.dash_share_text)
        val chooserTitle = getString(R.string.dash_share_chooser)
        viewLifecycleOwner.lifecycleScope.launch {
            val file = withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                File(dir, "bao_cao_lai_xe.png").also { f ->
                    FileOutputStream(f).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    bitmap.recycle()
                }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, shareText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, chooserTitle))
        }
    }

    // --------------------------------------------------------------- helpers

    private fun setWeight(view: View, value: Int, total: Int) {
        val params = view.layoutParams as LinearLayout.LayoutParams
        params.weight = if (total == 0) 0f else value.toFloat()
        view.visibility = if (total == 0 || value == 0) View.GONE else View.VISIBLE
        view.layoutParams = params
    }

    private fun color(@ColorRes id: Int): Int = ContextCompat.getColor(requireContext(), id)

    private fun dpInt(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun isSameDay(timestamp: Long): Boolean =
        StatsCalculator.startOfDay(timestamp) == StatsCalculator.startOfDay(System.currentTimeMillis())

    private fun formatToday(): String {
        val locale = resources.configuration.locales[0] ?: Locale.getDefault()
        val text = SimpleDateFormat("EEEE, dd/MM/yyyy", locale).format(Calendar.getInstance().time)
        return text.replaceFirstChar { it.titlecase(locale) }
    }

    private fun formatDuration(seconds: Long): String {
        val minutes = seconds / 60
        return if (minutes < 60) getString(R.string.dash_minutes, minutes.toInt())
        else getString(R.string.dash_hours_minutes, (minutes / 60).toInt(), (minutes % 60).toString().padStart(2, '0'))
    }

    private fun formatDistance(km: Double): String =
        if (km < 10) String.format(Locale.getDefault(), "%.1f km", km) else "${km.roundToInt()} km"

    override fun onDestroyView() {
        scoreAnimator?.cancel()
        scoreAnimator = null
        displayedScore = -1
        lastAiUpdate = -1L
        _binding = null
        super.onDestroyView()
    }
}
