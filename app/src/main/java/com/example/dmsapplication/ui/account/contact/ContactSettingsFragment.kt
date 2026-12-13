// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.account.contact

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.dmsapplication.R
import com.example.dmsapplication.data.repository.AlertRepository
import kotlinx.coroutines.launch

class ContactSettingsFragment : Fragment(R.layout.fragment_contact_settings) {
    private val alertRepository = AlertRepository()
    private lateinit var edtEmail1: EditText
    private lateinit var edtEmail2: EditText
    private lateinit var btnSave: Button
    private lateinit var btnBack: ImageView
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        edtEmail1 = view.findViewById(R.id.edtEmail1)
        edtEmail2 = view.findViewById(R.id.edtEmail2)
        btnSave = view.findViewById(R.id.btnSaveContacts)
        btnBack = view.findViewById(R.id.btnBack)
        loadExistingContacts()
        showVerificationBanner(view)
        btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        btnSave.setOnClickListener {
            val email1 = edtEmail1.text.toString().trim()
            val email2 = edtEmail2.text.toString().trim()
            val emailsToSave = mutableListOf<String>()
            if (email1.isNotEmpty()) emailsToSave.add(email1)
            if (email2.isNotEmpty()) emailsToSave.add(email2)
            saveContacts(emailsToSave)
        }
    }
    // The server only sends crash emails for verified accounts, so the user is reminded here.
    private fun showVerificationBanner(view: View) {
        val card = view.findViewById<View>(R.id.cardVerify)
        val resend = view.findViewById<Button>(R.id.btnResendVerify)
        viewLifecycleOwner.lifecycleScope.launch {
            card.visibility = if (alertRepository.isEmailVerified()) View.GONE else View.VISIBLE
        }
        resend.setOnClickListener {
            resend.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                val sent = alertRepository.sendVerificationEmail()
                Toast.makeText(requireContext(), if (sent) R.string.verify_email_sent else R.string.verify_email_failed, Toast.LENGTH_SHORT).show()
                resend.isEnabled = true
            }
        }
    }

    private fun loadExistingContacts() {
        lifecycleScope.launch {
            val contacts = alertRepository.getEmergencyContacts()
            if (contacts.isNotEmpty()) edtEmail1.setText(contacts[0])
            if (contacts.size > 1) edtEmail2.setText(contacts[1])
        }
    }
    private fun saveContacts(emails: List<String>) {
        btnSave.isEnabled = false
        btnSave.setText(R.string.saving)
        lifecycleScope.launch {
            try {
                alertRepository.saveEmergencyContacts(emails)
                Toast.makeText(requireContext(), R.string.contacts_saved, Toast.LENGTH_SHORT).show()
                parentFragmentManager.popBackStack()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), getString(R.string.save_error, e.message ?: ""), Toast.LENGTH_SHORT).show()
            } finally {
                btnSave.isEnabled = true
                btnSave.setText(R.string.contact_settings_btnsavecontacts)
            }
        }
    }
}