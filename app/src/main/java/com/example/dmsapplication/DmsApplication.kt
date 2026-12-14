// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication

import android.app.Application
import com.example.dmsapplication.alert.Notifications
import com.example.dmsapplication.ui.account.language.AppLanguage
import com.example.dmsapplication.ui.account.theme.AppTheme

class DmsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLanguage.ensureDefault(this)
        AppTheme.applySaved(this)
        Notifications.createChannels(this)
    }
}
