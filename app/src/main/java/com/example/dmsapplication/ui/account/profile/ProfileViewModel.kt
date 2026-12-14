// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.account.profile

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

data class Profile(val name: String, val email: String, val dob: String)

class ProfileViewModel : ViewModel() {
    private val user = FirebaseAuth.getInstance().currentUser
    private val document = user?.let { FirebaseFirestore.getInstance().collection("users").document(it.uid) }

    private val _profile = MutableLiveData<Profile>()
    val profile: LiveData<Profile> = _profile
    private val _saved = MutableLiveData<Boolean>()
    val saved: LiveData<Boolean> = _saved
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    init {
        val email = user?.email.orEmpty()
        _profile.value = Profile(user?.displayName.orEmpty(), email, "")
        document?.get()
            ?.addOnSuccessListener { snapshot ->
                _profile.value = Profile(
                    name = snapshot.getString("name") ?: user?.displayName.orEmpty(),
                    email = email,
                    dob = snapshot.getString("dob").orEmpty()
                )
            }
            ?.addOnFailureListener { _error.value = it.message }
    }

    fun save(name: String, dob: String) {
        val target = document ?: return
        user?.updateProfile(userProfileChangeRequest { displayName = name })
        val changes = mapOf("name" to name, "dob" to dob, "updatedAt" to System.currentTimeMillis())
        target.set(changes, SetOptions.merge())
            .addOnSuccessListener { _saved.value = true }
            .addOnFailureListener { _error.value = it.message }
    }
}
