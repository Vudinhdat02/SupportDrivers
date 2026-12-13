// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.dmsapplication.data.repository.StatsRepository
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        FirebaseAuth.getInstance().currentUser ?: return Result.failure()
        val repository = StatsRepository(applicationContext)
        val allSynced = repository.getUnsynced().map { repository.syncToServer(it) }.all { it }
        return if (allSynced) Result.success() else Result.retry()
    }

    companion object {
        private val onlineOnly = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun scheduleImmediate(context: Context) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(onlineOnly).build()
            WorkManager.getInstance(context).enqueueUniqueWork("sync_immediate", ExistingWorkPolicy.REPLACE, request)
        }

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).setConstraints(onlineOnly).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("sync_periodic", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
