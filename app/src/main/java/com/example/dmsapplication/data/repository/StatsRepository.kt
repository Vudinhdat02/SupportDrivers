// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.data.repository

import android.content.Context
import com.example.dmsapplication.data.local.AppDatabase
import com.example.dmsapplication.data.model.DriverStats
import com.example.dmsapplication.data.remote.LocalServerService
import com.example.dmsapplication.drive.DriveSettings
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

class StatsRepository(private val context: Context) {
    private val dao = AppDatabase.getInstance(context).statsDao()
    private val settings = DriveSettings(context)

    suspend fun saveStats(stats: DriverStats): Long = dao.insert(stats)

    fun getRecentStatsByUser(userId: String): Flow<List<DriverStats>> =
        dao.getRecentByUser(userId, System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7))

    fun getStatsSince(userId: String, since: Long): Flow<List<DriverStats>> = dao.getRecentByUser(userId, since)

    suspend fun getUnsynced(): List<DriverStats> = dao.getUnsynced()

    suspend fun getDrowsyPlaces(userId: String): List<DriverStats> = dao.getDrowsyPlaces(userId)

    /** Uploads the photo when the storage setting allows it, then saves the record to Firestore. */
    suspend fun syncToServer(stats: DriverStats): Boolean {
        val storage = settings.photoStorage
        val photo = stats.localImagePath.takeIf { it.isNotEmpty() }?.let(::File)?.takeIf { it.exists() }
        var synced = stats.copy(isSynced = true)

        if (photo != null && storage.uploads) {
            val remotePath = uploadPhoto(photo) ?: return false
            synced = synced.copy(cloudImageUrl = LocalServerService.absoluteUrl(remotePath))
            if (!storage.keepsLocalCopy) {
                photo.delete()
                synced = synced.copy(localImagePath = "")
            }
        }
        if (!saveToFirestore(synced.copy(localImagePath = ""))) return false
        dao.update(synced)
        return true
    }

    suspend fun deletePhotosBefore(userId: String, before: Long) {
        dao.getWithPhotosBefore(userId, before).forEach { removePhoto(it) }
    }

    suspend fun deleteAllPhotos(userId: String) {
        dao.getWithPhotos(userId).forEach { removePhoto(it) }
        try {
            LocalServerService.api.listImages().body().orEmpty().forEach { LocalServerService.api.deleteImage(it.id) }
        } catch (_: Exception) {
        }
    }

    fun localPhotoBytes(): Long =
        File(context.filesDir, "alerts").listFiles()?.sumOf { it.length() } ?: 0L

    suspend fun fetchFromCloud(userId: String) {
        if (!firebaseReady()) return
        try {
            val snapshot = FirebaseFirestore.getInstance().collection("driver_stats")
                .whereEqualTo("userId", userId).get().await()
            snapshot.toObjects(DriverStats::class.java).forEach { remote ->
                // Ids differ between phones, so the same event is recognised by user and time.
                if (dao.countByUserAndTimestamp(remote.userId, remote.timestamp) == 0) {
                    dao.insertIgnoreConflict(remote.copy(id = 0, localImagePath = ""))
                }
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun removePhoto(stats: DriverStats) {
        if (stats.localImagePath.isNotEmpty()) File(stats.localImagePath).delete()
        if (stats.cloudImageUrl.isNotEmpty()) deleteServerImage(stats.cloudImageUrl)
        val cleared = stats.copy(localImagePath = "", cloudImageUrl = "")
        dao.update(cleared)
        if (stats.isSynced) saveToFirestore(cleared)
    }

    private suspend fun uploadPhoto(photo: File): String? = try {
        val body = MultipartBody.Part.createFormData(
            "file", photo.name, photo.asRequestBody("image/jpeg".toMediaTypeOrNull())
        )
        val response = LocalServerService.api.uploadImage(body)
        if (response.isSuccessful) response.body()?.path else null
    } catch (e: Exception) {
        null
    }

    private suspend fun deleteServerImage(imageUrl: String) {
        val imageId = imageUrl.substringBefore('?').substringAfterLast('/')
        if (runCatching { UUID.fromString(imageId) }.isFailure) return
        try {
            LocalServerService.api.deleteImage(imageId)
        } catch (_: Exception) {
        }
    }

    private suspend fun saveToFirestore(stats: DriverStats): Boolean {
        if (!firebaseReady()) return false
        return try {
            FirebaseFirestore.getInstance().collection("driver_stats")
                .document("${stats.userId}_${stats.timestamp}")
                .set(stats).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun firebaseReady() = FirebaseApp.getApps(context).isNotEmpty()
}
