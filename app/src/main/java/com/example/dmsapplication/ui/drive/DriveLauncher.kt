// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.drive

import android.content.Context
import android.content.Intent
import com.example.dmsapplication.drive.DriveSession
import com.example.dmsapplication.ml.DriverProfile
import com.example.dmsapplication.ui.calibration.CalibrationActivity

object DriveLauncher {
    /** A first trip always starts with calibration, because the default eye threshold gives many false alarms. */
    fun startOrOpen(context: Context) {
        if (DriveSession.isRunning.value || DriverProfile(context).isCalibrated) {
            DriveActivity.open(context)
            return
        }
        context.startActivity(
            Intent(context, CalibrationActivity::class.java).putExtra(CalibrationActivity.EXTRA_START_DRIVE, true)
        )
    }
}
