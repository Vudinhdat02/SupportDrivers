// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.settingView.language

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Ngôn ngữ hiển thị của toàn ứng dụng (per-app language).
 * Android 13+ lưu lựa chọn trong hệ thống; Android thấp hơn được AppCompat tự lưu
 * nhờ AppLocalesMetadataHolderService (autoStoreLocales) khai báo trong manifest.
 */
object AppLanguage {
    const val VIETNAMESE = "vi"
    const val ENGLISH = "en"

    val supported = listOf(VIETNAMESE, ENGLISH)

    /** Mã ngôn ngữ đang dùng; mặc định tiếng Việt khi người dùng chưa chọn. */
    fun current(): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        val language = if (locales.isEmpty) null else locales[0]?.language
        return if (language == ENGLISH) ENGLISH else VIETNAMESE
    }

    fun apply(language: String) {
        val tag = if (language in supported) language else VIETNAMESE
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    /**
     * Lần chạy đầu tiên: cố định tiếng Việt thay vì theo ngôn ngữ của máy.
     * Dùng cờ riêng vì trên Android < 13 AppCompat chỉ nạp ngôn ngữ đã lưu khi Activity
     * đầu tiên được tạo, nên lúc Application.onCreate danh sách ngôn ngữ luôn rỗng.
     */
    fun ensureDefault(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_INITIALIZED, false)) return
        prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
        if (AppCompatDelegate.getApplicationLocales().isEmpty) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(VIETNAMESE))
        }
    }

    private const val PREFS_NAME = "dms_language"
    private const val KEY_INITIALIZED = "initialized"
}