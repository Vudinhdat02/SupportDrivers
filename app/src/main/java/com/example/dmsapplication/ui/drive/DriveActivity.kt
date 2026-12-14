// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.drive

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.dmsapplication.R
import com.example.dmsapplication.alert.LockScreenAccess
import com.example.dmsapplication.alert.CrashCountdownActivity
import com.example.dmsapplication.databinding.ActivityDriveHudBinding
import com.example.dmsapplication.drive.DriveService
import com.example.dmsapplication.drive.DriveSession
import com.example.dmsapplication.drive.DriveSettings
import com.example.dmsapplication.drive.DriverStatus
import com.example.dmsapplication.drive.GpsState
import com.example.dmsapplication.drive.TripCounters
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Locale

/** The dark driving screen. It only shows [DriveSession]; the work happens in [DriveService]. */
class DriveActivity : AppCompatActivity() {
    private lateinit var binding: ActivityDriveHudBinding
    private lateinit var settings: DriveSettings
    private var sawTripRunning = false

    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            if (granted[Manifest.permission.CAMERA] == true || hasCamera()) {
                DriveService.start(this)
                LockScreenAccess.askOnce(this)
            } else {
                Toast.makeText(this, R.string.camera_permission_needed, Toast.LENGTH_LONG).show()
                finish()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The screen is always dark, so the bar icons stay white in the light theme too.
        val darkBars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(darkBars, darkBars)
        binding = ActivityDriveHudBinding.inflate(layoutInflater)
        setContentView(binding.root)
        settings = DriveSettings(this)
        ViewCompat.setOnApplyWindowInsetsListener(binding.hudRoot) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val padding = (16 * resources.displayMetrics.density).toInt()
            view.setPadding(bars.left + padding, bars.top + padding, bars.right + padding, bars.bottom + padding)
            insets
        }

        binding.btnOptions.setOnClickListener { MonitorOptionsSheet().show(supportFragmentManager, "options") }
        binding.btnEndTrip.setOnClickListener { DriveService.stop(this) }
        binding.btnRestStop.setOnClickListener { openRestStop() }

        if (!DriveSession.isRunning.value) permissionRequest.launch(neededPermissions())
        observeSession()
    }

    fun refreshCamera() = showCamera(DriveSession.preview.value != null)

    override fun onResume() {
        super.onResume()
        showCamera(DriveSession.preview.value != null)
    }

    private fun observeSession() {
        repeatWhileVisible {
            combine(DriveSession.status, DriveSession.alertLevel) { status, level -> status to level }
                .collect { (status, level) -> showStatus(status, level) }
        }
        repeatWhileVisible {
            DriveSession.faceResult.collect { binding.faceMesh.show(it, DriveSession.alertLevel.value) }
        }
        repeatWhileVisible { DriveSession.preview.collect { showCamera(it != null) } }
        repeatWhileVisible {
            combine(DriveSession.speedKmh, DriveSession.gpsState) { speed, gps -> speed to gps }
                .collect { (speed, gps) -> showSpeed(speed, gps) }
        }
        repeatWhileVisible { DriveSession.tripCounters.collect(::showCounters) }
        repeatWhileVisible {
            DriveSession.notice.collect { notice ->
                binding.tvNotice.visibility = if (notice == null) View.GONE else View.VISIBLE
                notice?.let { binding.tvNotice.setText(it.message) }
            }
        }
        repeatWhileVisible { DriveSession.isMoving.collect(::lockWhileMoving) }
        repeatWhileVisible {
            combine(DriveSession.restStopRequested, DriveSession.isMoving) { wanted, moving -> wanted && !moving }
                .collect { openNow -> if (openNow) openRestStop() }
        }
        repeatWhileVisible {
            DriveSession.crashSecondsLeft.map { it != null }.distinctUntilChanged().collect { counting ->
                if (counting) startActivity(Intent(this, CrashCountdownActivity::class.java))
            }
        }
        repeatWhileVisible {
            DriveSession.isRunning.collect { running ->
                if (running) sawTripRunning = true else if (sawTripRunning) finish()
            }
        }
        repeatWhileVisible {
            while (true) {
                showTripTime()
                delay(1_000L)
            }
        }
    }

    private fun showStatus(status: DriverStatus, level: Int) {
        val color = ContextCompat.getColor(this, FaceMeshView.colorForLevel(level))
        binding.tvStatus.setText(status.label)
        binding.tvStatus.setTextColor(if (status.isMonitoring) color else ContextCompat.getColor(this, R.color.hud_text_muted))
        binding.cameraFrame.strokeColor = if (status.isMonitoring) color else ContextCompat.getColor(this, R.color.hud_border)
    }

    private fun showCamera(previewReady: Boolean) {
        val visible = settings.showCamera
        binding.viewFinder.visibility = if (visible) View.VISIBLE else View.INVISIBLE
        binding.tvCameraOff.visibility = if (visible) View.GONE else View.VISIBLE
        binding.faceMesh.visibility = if (visible && settings.showFaceMesh) View.VISIBLE else View.GONE
        val preview = DriveSession.preview.value
        if (previewReady && preview != null) {
            preview.setSurfaceProvider(if (visible) binding.viewFinder.surfaceProvider else null)
        }
    }

    private fun showSpeed(speed: Float, gps: GpsState) {
        binding.tvSpeed.text = speed.toInt().toString()
        binding.tvGps.setText(
            when (gps) {
                GpsState.OFF -> R.string.gps_off
                GpsState.SEARCHING -> R.string.gps_searching
                GpsState.WEAK -> R.string.gps_weak
                GpsState.OK -> R.string.gps_ok
            }
        )
    }

    private fun showCounters(counters: TripCounters) {
        binding.tvCountDrowsy.text = counters.drowsy.toString()
        binding.tvCountDistracted.text = counters.distracted.toString()
        binding.tvCountYawn.text = counters.yawns.toString()
    }

    private fun lockWhileMoving(moving: Boolean) {
        binding.btnEndTrip.isEnabled = !moving
        binding.btnRestStop.isEnabled = !moving
        binding.tvHandsFree.visibility = if (moving) View.VISIBLE else View.INVISIBLE
    }

    private fun showTripTime() {
        val startedAt = DriveSession.tripStartedAt.value
        if (startedAt == 0L) return
        val seconds = (System.currentTimeMillis() - startedAt) / 1000
        binding.tvTripTime.text = if (seconds >= 3600) {
            String.format(Locale.US, "%d:%02d:%02d", seconds / 3600, seconds % 3600 / 60, seconds % 60)
        } else {
            String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
        }
    }

    private fun openRestStop() {
        DriveSession.requestRestStop(false)
        val query = Uri.encode(getString(R.string.rest_stop_query))
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$query")))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_app_for_link, Toast.LENGTH_SHORT).show()
        }
    }

    private fun neededPermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) list.add(Manifest.permission.POST_NOTIFICATIONS)
        return list.toTypedArray()
    }

    private fun hasCamera() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun repeatWhileVisible(block: suspend () -> Unit) {
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { block() } }
    }

    companion object {

        fun open(context: Context) = context.startActivity(Intent(context, DriveActivity::class.java))
    }
}
