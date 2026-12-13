// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.drive

import android.content.Context
import androidx.core.content.edit
import com.example.dmsapplication.photos.PhotoStorage

class DriveSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("drive_settings", Context.MODE_PRIVATE)

    var useGps: Boolean
        get() = prefs.getBoolean("use_gps", true)
        set(value) = prefs.edit { putBoolean("use_gps", value) }

    var showCamera: Boolean
        get() = prefs.getBoolean("show_camera", true)
        set(value) = prefs.edit { putBoolean("show_camera", value) }

    var showFaceMesh: Boolean
        get() = prefs.getBoolean("show_face_mesh", false)
        set(value) = prefs.edit { putBoolean("show_face_mesh", value) }

    var sunglassesMode: Boolean
        get() = prefs.getBoolean("sunglasses", false)
        set(value) = prefs.edit { putBoolean("sunglasses", value) }

    var detectYawn: Boolean
        get() = prefs.getBoolean("detect_yawn", true)
        set(value) = prefs.edit { putBoolean("detect_yawn", value) }

    var vibrate: Boolean
        get() = prefs.getBoolean("vibrate", true)
        set(value) = prefs.edit { putBoolean("vibrate", value) }

    var voice: Boolean
        get() = prefs.getBoolean("voice", true)
        set(value) = prefs.edit { putBoolean("voice", value) }

    var detectHarshDriving: Boolean
        get() = prefs.getBoolean("harsh_driving", true)
        set(value) = prefs.edit { putBoolean("harsh_driving", value) }

    var warnHotspots: Boolean
        get() = prefs.getBoolean("hotspots", true)
        set(value) = prefs.edit { putBoolean("hotspots", value) }

    var photoStorage: PhotoStorage
        get() = PhotoStorage.fromKey(prefs.getString("photo_storage", null))
        set(value) = prefs.edit { putString("photo_storage", value.key) }
}
