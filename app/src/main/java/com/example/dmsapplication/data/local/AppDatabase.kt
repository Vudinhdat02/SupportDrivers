// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.dmsapplication.data.model.DriverStats
import com.example.dmsapplication.data.model.Trip
import com.example.dmsapplication.data.model.UserAccount

@Database(
    entities = [DriverStats::class, UserAccount::class, Trip::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun statsDao(): StatsDao
    abstract fun userDao(): UserDao
    abstract fun tripDao(): TripDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        private val ADD_YAWN_COUNT = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE driver_stats ADD COLUMN yawnCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val ADD_TRIPS_AND_PLACES = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE driver_stats ADD COLUMN harshCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE driver_stats ADD COLUMN latitude REAL")
                db.execSQL("ALTER TABLE driver_stats ADD COLUMN longitude REAL")
                db.execSQL("ALTER TABLE driver_stats ADD COLUMN tripId INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS trips (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "userId TEXT NOT NULL, startTime INTEGER NOT NULL, endTime INTEGER NOT NULL, " +
                        "distanceMeters REAL NOT NULL, maxSpeedKmh REAL NOT NULL, " +
                        "drowsyCount INTEGER NOT NULL, distractedCount INTEGER NOT NULL, " +
                        "yawnCount INTEGER NOT NULL, harshBrakeCount INTEGER NOT NULL, " +
                        "harshAccelCount INTEGER NOT NULL, score INTEGER NOT NULL)"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "dms_database")
                .addMigrations(ADD_YAWN_COUNT, ADD_TRIPS_AND_PLACES)
                .fallbackToDestructiveMigration()
                .build()
                .also { instance = it }
        }
    }
}
