// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.alert

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.example.dmsapplication.R

object Notifications {
    const val DRIVE_CHANNEL = "drive"
    const val ALERT_CHANNEL = "alerts"

    const val DRIVE_ID = 1
    const val CRASH_ID = 2
    const val CRASH_RESULT_ID = 3

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(DRIVE_CHANNEL, context.getString(R.string.channel_drive), NotificationManager.IMPORTANCE_LOW)
        )
        manager.createNotificationChannel(
            NotificationChannel(ALERT_CHANNEL, context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH)
        )
    }
}
