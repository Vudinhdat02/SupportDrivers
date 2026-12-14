// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.account

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AccountViewModel : ViewModel() {
    private val auth = FirebaseAuth.getInstance()
    private val _name = MutableStateFlow(fallbackName())

    /** The name from the profile screen; accounts made before it existed only have an email. */
    val name: StateFlow<String> = _name
    val email: String get() = auth.currentUser?.email.orEmpty()

    fun refresh() {
        val uid = auth.currentUser?.uid ?: return
        _name.value = fallbackName()
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
            .addOnSuccessListener { doc -> doc.getString("name")?.takeIf { it.isNotBlank() }?.let { _name.value = it } }
    }

    fun logout() = auth.signOut()

    private fun fallbackName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore('@')
}
