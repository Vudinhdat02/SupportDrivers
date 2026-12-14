// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.alert

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.dmsapplication.R
import com.example.dmsapplication.databinding.ActivityCrashCountdownBinding
import com.example.dmsapplication.drive.DriveService
import com.example.dmsapplication.drive.DriveSession
import kotlinx.coroutines.launch

/** Full red screen shown after a crash. The countdown itself runs in [DriveService]. */
class CrashCountdownActivity : AppCompatActivity() {
    private lateinit var binding: ActivityCrashCountdownBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The screen is always dark, so the bar icons stay white in the light theme too.
        val darkBars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(darkBars, darkBars)
        showOverLockScreen()
        binding = ActivityCrashCountdownBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val padding = resources.getDimensionPixelSize(R.dimen.screen_padding)
        ViewCompat.setOnApplyWindowInsetsListener(binding.crashRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.crashContent.setPadding(bars.left + padding, bars.top + padding, bars.right + padding, bars.bottom + padding)
            insets
        }

        binding.btnImOk.setOnClickListener { DriveService.cancelCrash(this) }
        binding.btnSendNow.setOnClickListener { DriveService.sendCrashNow(this) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                DriveSession.crashSecondsLeft.collect { seconds ->
                    if (seconds == null) finish() else showSeconds(seconds)
                }
            }
        }
    }

    private fun showSeconds(seconds: Int) {
        binding.tvCountdown.text = seconds.toString()
        binding.progressCountdown.progress = seconds
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
