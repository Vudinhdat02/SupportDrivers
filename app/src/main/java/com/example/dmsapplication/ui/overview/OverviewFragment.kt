// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.overview

import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.dmsapplication.R
import com.example.dmsapplication.data.model.Trip
import com.example.dmsapplication.databinding.FragmentOverviewBinding
import com.example.dmsapplication.drive.DriveSession
import com.example.dmsapplication.ml.DriverProfile
import com.example.dmsapplication.ui.calibration.CalibrationActivity
import com.example.dmsapplication.ui.drive.DriveLauncher
import com.example.dmsapplication.ui.trips.TripTexts
import kotlinx.coroutines.launch
import java.util.Date

class OverviewFragment : Fragment() {
    private var _binding: FragmentOverviewBinding? = null
    private val binding get() = _binding!!
    private val viewModel: OverviewViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentOverviewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.tvToday.text = DateFormat.format("EEEE, dd/MM/yyyy", Date())
        binding.btnStartTrip.setOnClickListener { DriveLauncher.startOrOpen(requireContext()) }
        binding.cardCalibrate.setOnClickListener {
            startActivity(Intent(requireContext(), CalibrationActivity::class.java))
        }
        setTileLabels()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.userName.collect(::showGreeting) }
                launch { viewModel.today.collect(::showToday) }
                launch { viewModel.lastTrip.collect(::showLastTrip) }
                launch { DriveSession.isRunning.collect(::showTripState) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        binding.cardCalibrate.visibility =
            if (DriverProfile(requireContext()).isCalibrated) View.GONE else View.VISIBLE
    }

    private fun showGreeting(name: String) {
        binding.tvGreeting.text =
            if (name.isBlank()) getString(R.string.overview_hello) else getString(R.string.overview_hello_name, name)
    }

    private fun setTileLabels() {
        binding.tileDrowsy.tvTileLabel.setText(R.string.event_drowsy)
        binding.tileDistracted.tvTileLabel.setText(R.string.event_head)
        binding.tileYawn.tvTileLabel.setText(R.string.event_yawn)
    }

    private fun showToday(today: TodaySummary) {
        binding.tvScore.text = today.score.toString()
        binding.scoreRing.setProgressCompat(today.score, true)
        val (state, color) = when {
            today.score >= 80 -> R.string.dash_status_good to R.color.success
            today.score >= 50 -> R.string.dash_status_warn to R.color.warning
            else -> R.string.dash_status_danger to R.color.danger
        }
        binding.scoreRing.setIndicatorColor(ContextCompat.getColor(requireContext(), color))
        binding.tvScoreState.setText(state)
        binding.tvScoreState.setTextColor(ContextCompat.getColor(requireContext(), color))
        binding.tvScoreHint.text = getString(R.string.overview_score_hint, today.drowsy + today.distracted)
        binding.tileDrowsy.tvTileValue.text = today.drowsy.toString()
        binding.tileDistracted.tvTileValue.text = today.distracted.toString()
        binding.tileYawn.tvTileValue.text = today.yawns.toString()
    }

    private fun showLastTrip(trip: Trip?) {
        if (trip == null) {
            binding.tvLastTripTitle.setText(R.string.overview_no_trip)
            binding.tvLastTripDetail.text = ""
            binding.tvLastTripScore.text = ""
            return
        }
        binding.tvLastTripTitle.text = TripTexts.title(requireContext(), trip)
        binding.tvLastTripDetail.text = TripTexts.summary(requireContext(), trip)
        binding.tvLastTripScore.text = trip.score.toString()
        binding.tvLastTripScore.setTextColor(ContextCompat.getColor(requireContext(), TripTexts.scoreColor(trip.score)))
    }

    private fun showTripState(running: Boolean) {
        binding.tvReadyChip.setText(if (running) R.string.overview_running_chip else R.string.overview_ready_chip)
        binding.tvReadyTitle.setText(if (running) R.string.overview_running_title else R.string.overview_ready_title)
        binding.tvReadyText.setText(if (running) R.string.overview_running_text else R.string.overview_ready_text)
        binding.btnStartTrip.setText(if (running) R.string.overview_open_drive else R.string.overview_start_trip)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
