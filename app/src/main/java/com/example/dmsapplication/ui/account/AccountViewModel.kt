// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.account

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth

class AccountViewModel : ViewModel() {
    private val auth = FirebaseAuth.getInstance()

    val name: String get() = auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore('@')
    val email: String get() = auth.currentUser?.email.orEmpty()

    fun logout() = auth.signOut()
}
