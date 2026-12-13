// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.dmsapplication.data.model.DriverStats
import kotlinx.coroutines.flow.Flow

@Dao
interface StatsDao {
    @Insert
    suspend fun insert(stats: DriverStats): Long

    @Update
    suspend fun update(stats: DriverStats)

    @Delete
    suspend fun delete(stats: DriverStats)

    @Query("SELECT * FROM driver_stats WHERE userId = :userId AND timestamp >= :since ORDER BY timestamp DESC")
    fun getRecentByUser(userId: String, since: Long): Flow<List<DriverStats>>

    @Query("SELECT * FROM driver_stats WHERE isSynced = 0")
    suspend fun getUnsynced(): List<DriverStats>

    @Query("SELECT * FROM driver_stats WHERE userId = :userId AND timestamp < :before AND (localImagePath != '' OR cloudImageUrl != '')")
    suspend fun getWithPhotosBefore(userId: String, before: Long): List<DriverStats>

    @Query("SELECT * FROM driver_stats WHERE userId = :userId AND (localImagePath != '' OR cloudImageUrl != '')")
    suspend fun getWithPhotos(userId: String): List<DriverStats>

    @Query("SELECT * FROM driver_stats WHERE userId = :userId AND latitude IS NOT NULL AND (drowsyCount > 0 OR yawnCount > 0)")
    suspend fun getDrowsyPlaces(userId: String): List<DriverStats>

    @Query("SELECT COUNT(*) FROM driver_stats WHERE userId = :userId AND timestamp = :timestamp")
    suspend fun countByUserAndTimestamp(userId: String, timestamp: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreConflict(stats: DriverStats): Long
}
