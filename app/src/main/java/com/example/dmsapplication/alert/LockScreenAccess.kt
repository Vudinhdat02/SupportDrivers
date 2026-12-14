// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.alert

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.edit
import com.example.dmsapplication.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Xiaomi phones hide every app behind the lock screen until the user turns on
 * "Show on lock screen" by hand, so the red crash screen would never be seen there.
 */
object LockScreenAccess {
    private const val PREFS = "lock_screen_access"
    private const val KEY_ASKED = "asked"
    private val XIAOMI_BRANDS = setOf("xiaomi", "redmi", "poco")

    val needed: Boolean
        get() = Build.MANUFACTURER.lowercase() in XIAOMI_BRANDS || Build.BRAND.lowercase() in XIAOMI_BRANDS

    /** Explains the setting once, the first time a trip is started on a Xiaomi phone. */
    fun askOnce(activity: Activity) {
        if (!needed) return
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ASKED, false)) return
        prefs.edit { putBoolean(KEY_ASKED, true) }
        explain(activity)
    }

    fun explain(activity: Activity) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.lock_screen_title)
            .setMessage(R.string.lock_screen_text)
            .setPositiveButton(R.string.lock_screen_open) { _, _ -> openSettings(activity) }
            .setNegativeButton(R.string.lock_screen_later, null)
            .show()
    }

    private fun openSettings(context: Context) {
        val miui = Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", context.packageName)
        // Phones without the MIUI editor, or that refuse it, get the normal app settings page.
        try {
            context.startActivity(miui)
        } catch (e: RuntimeException) {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            )
        }
    }
}
