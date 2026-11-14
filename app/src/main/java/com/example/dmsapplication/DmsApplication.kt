// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication

import android.app.Application
import com.example.dmsapplication.ui.settingView.language.AppLanguage

class DmsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLanguage.ensureDefault(this)
    }
}
