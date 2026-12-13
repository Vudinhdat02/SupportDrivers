// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.alert

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.dmsapplication.R
import com.example.dmsapplication.data.repository.AlertRepository
import com.example.dmsapplication.data.repository.CrashAlertResult
import java.util.concurrent.TimeUnit

/**
 * Sends the crash email in the background. WorkManager keeps retrying while there
 * is no network, so a crash in a tunnel is still reported once the phone is online.
 */
class CrashAlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val latitude = inputData.getDouble(KEY_LAT, Double.NaN).takeUnless { it.isNaN() }
        val longitude = inputData.getDouble(KEY_LNG, Double.NaN).takeUnless { it.isNaN() }
        val result = AlertRepository().sendCrashAlert(latitude, longitude)
        if (result == CrashAlertResult.NETWORK_ERROR && runAttemptCount < MAX_ATTEMPTS) return Result.retry()
        showResult(result)
        return if (result == CrashAlertResult.SENT) Result.success() else Result.failure()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo =
        ForegroundInfo(Notifications.CRASH_RESULT_ID, notification(R.string.crash_sending))

    private fun showResult(result: CrashAlertResult) {
        val text = when (result) {
            CrashAlertResult.SENT -> R.string.alert_sent
            CrashAlertResult.NO_CONTACTS -> R.string.alert_no_contacts
            CrashAlertResult.EMAIL_NOT_VERIFIED -> R.string.alert_email_not_verified
            CrashAlertResult.LIMIT_REACHED -> R.string.alert_limit_reached
            CrashAlertResult.NETWORK_ERROR -> R.string.alert_failed
        }
        val allowed = ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (allowed) NotificationManagerCompat.from(applicationContext).notify(Notifications.CRASH_RESULT_ID, notification(text))
    }

    private fun notification(text: Int) =
        NotificationCompat.Builder(applicationContext, Notifications.ALERT_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_driveguard)
            .setContentTitle(applicationContext.getString(R.string.crash_title))
            .setContentText(applicationContext.getString(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

    companion object {
        private const val KEY_LAT = "lat"
        private const val KEY_LNG = "lng"
        private const val MAX_ATTEMPTS = 10

        fun send(context: Context, latitude: Double?, longitude: Double?) {
            val request = OneTimeWorkRequestBuilder<CrashAlertWorker>()
                .setInputData(workDataOf(KEY_LAT to (latitude ?: Double.NaN), KEY_LNG to (longitude ?: Double.NaN)))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("crash_alert", ExistingWorkPolicy.KEEP, request)
        }
    }
}
