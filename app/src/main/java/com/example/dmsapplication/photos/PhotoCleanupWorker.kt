// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.photos

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.dmsapplication.data.repository.StatsRepository
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit

/** Once a day: delete event photos older than three days on the phone and on the server. */
class PhotoCleanupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val threeDaysAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(KEEP_DAYS)
        StatsRepository(applicationContext).deletePhotosBefore(userId, threeDaysAgo)
        return Result.success()
    }

    companion object {
        const val KEEP_DAYS = 3L

        fun scheduleDaily(context: Context) {
            val request = PeriodicWorkRequestBuilder<PhotoCleanupWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("photo_cleanup", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
