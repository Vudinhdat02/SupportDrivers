// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.drive

import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import androidx.lifecycle.lifecycleScope
import com.example.dmsapplication.databinding.SheetMonitorOptionsBinding
import com.example.dmsapplication.drive.DriveService
import com.example.dmsapplication.drive.DriveSession
import com.example.dmsapplication.drive.DriveSettings
import com.example.dmsapplication.ml.DriverProfile
import com.example.dmsapplication.ui.calibration.CalibrationActivity
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.launch
import java.util.Locale

class MonitorOptionsSheet : BottomSheetDialogFragment() {
    private var _binding: SheetMonitorOptionsBinding? = null
    private val binding get() = _binding!!
    private lateinit var settings: DriveSettings
    private lateinit var profile: DriverProfile

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetMonitorOptionsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        settings = DriveSettings(requireContext())
        profile = DriverProfile(requireContext())

        bind(binding.switchCamera, settings.showCamera) { settings.showCamera = it }
        bind(binding.switchFaceMesh, settings.showFaceMesh) { settings.showFaceMesh = it }
        bind(binding.switchSunglasses, settings.sunglassesMode) { settings.sunglassesMode = it }
        bind(binding.switchYawn, settings.detectYawn) { settings.detectYawn = it }
        bind(binding.switchVoice, settings.voice) { settings.voice = it }
        bind(binding.switchVibrate, settings.vibrate) { settings.vibrate = it }
        bind(binding.switchHarsh, settings.detectHarshDriving) { settings.detectHarshDriving = it }
        bind(binding.switchHotspots, settings.warnHotspots) { settings.warnHotspots = it }
        bind(binding.switchGps, settings.useGps) { settings.useGps = it }

        binding.sliderEar.value = roundToStep(profile.earThreshold)
        showEar(profile.earThreshold)
        binding.sliderEar.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            profile.earThreshold = value
            showEar(value)
            DriveService.applySettings(requireContext())
        }
        binding.btnRecalibrate.setOnClickListener {
            startActivity(Intent(requireContext(), CalibrationActivity::class.java))
            dismiss()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            DriveSession.isMoving.collect { moving -> lockWhileMoving(moving) }
        }
    }

    private fun bind(switch: CompoundButton, value: Boolean, save: (Boolean) -> Unit) {
        switch.isChecked = value
        switch.setOnCheckedChangeListener { _, checked ->
            save(checked)
            DriveService.applySettings(requireContext())
        }
    }

    private fun lockWhileMoving(moving: Boolean) {
        binding.tvOptionsLocked.visibility = if (moving) View.VISIBLE else View.GONE
        listOf(
            binding.switchCamera, binding.switchFaceMesh, binding.switchSunglasses, binding.switchYawn,
            binding.switchVoice, binding.switchVibrate, binding.switchHarsh, binding.switchHotspots,
            binding.switchGps, binding.sliderEar, binding.btnRecalibrate
        ).forEach { it.isEnabled = !moving }
    }

    private fun roundToStep(value: Float) = (Math.round(value * 100) / 100f)
        .coerceIn(DriverProfile.MIN_EAR_THRESHOLD, DriverProfile.MAX_EAR_THRESHOLD)

    private fun showEar(value: Float) {
        binding.tvEarValue.text = String.format(Locale.US, "%.2f", value)
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        (activity as? DriveActivity)?.refreshCamera()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
