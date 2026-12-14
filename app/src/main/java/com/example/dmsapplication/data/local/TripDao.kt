// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.dmsapplication.data.model.Trip
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    @Insert
    suspend fun insert(trip: Trip): Long

    @Update
    suspend fun update(trip: Trip)

    @Delete
    suspend fun delete(trip: Trip)

    @Query("SELECT * FROM trips WHERE userId = :userId ORDER BY startTime DESC")
    fun observeTrips(userId: String): Flow<List<Trip>>

    @Query("SELECT * FROM trips WHERE userId = :userId AND endTime > 0 ORDER BY startTime DESC LIMIT 1")
    fun observeLastTrip(userId: String): Flow<Trip?>
}
