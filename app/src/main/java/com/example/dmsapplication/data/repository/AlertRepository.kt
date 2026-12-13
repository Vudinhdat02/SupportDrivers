// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.data.repository

import com.example.dmsapplication.data.remote.CrashAlertRequest
import com.example.dmsapplication.data.remote.LocalServerService
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

enum class CrashAlertResult { SENT, NO_CONTACTS, EMAIL_NOT_VERIFIED, LIMIT_REACHED, NETWORK_ERROR }

class AlertRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    suspend fun getEmergencyContacts(): List<String> {
        val userId = auth.currentUser?.uid ?: return emptyList()
        return try {
            val doc = firestore.collection("users").document(userId).get().await()
            (doc.get("emergencyEmails") as? List<*>)?.filterIsInstance<String>().orEmpty()
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveEmergencyContacts(emails: List<String>) {
        val userId = auth.currentUser?.uid ?: return
        firestore.collection("users").document(userId)
            .set(hashMapOf("emergencyEmails" to emails), SetOptions.merge()).await()
    }

    suspend fun isEmailVerified(): Boolean {
        val user = auth.currentUser ?: return false
        return try {
            user.reload().await()
            user.getIdToken(true).await()
            user.isEmailVerified
        } catch (e: Exception) {
            user.isEmailVerified
        }
    }

    suspend fun sendVerificationEmail(): Boolean = try {
        auth.currentUser?.sendEmailVerification()?.await()
        true
    } catch (e: Exception) {
        false
    }

    suspend fun sendCrashAlert(latitude: Double?, longitude: Double?): CrashAlertResult {
        return try {
            val response = LocalServerService.api.sendCrashAlert(CrashAlertRequest(latitude, longitude))
            when {
                response.isSuccessful && response.body()?.success == true -> CrashAlertResult.SENT
                response.code() == 400 -> CrashAlertResult.NO_CONTACTS
                response.code() == 403 -> CrashAlertResult.EMAIL_NOT_VERIFIED
                response.code() == 429 -> CrashAlertResult.LIMIT_REACHED
                else -> CrashAlertResult.NETWORK_ERROR
            }
        } catch (e: Exception) {
            CrashAlertResult.NETWORK_ERROR
        }
    }
}
