// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.account.contact

import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.dmsapplication.R
import com.example.dmsapplication.data.repository.AlertRepository
import com.example.dmsapplication.databinding.FragmentContactSettingsBinding
import com.example.dmsapplication.ui.account.showHeader
import kotlinx.coroutines.launch

class ContactSettingsFragment : Fragment() {
    private var _binding: FragmentContactSettingsBinding? = null
    private val binding get() = _binding!!
    private val repository = AlertRepository()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentContactSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        showHeader(binding.header, R.string.contact_settings_label1)
        binding.btnSaveContacts.setOnClickListener { save() }
        binding.btnResendVerify.setOnClickListener { resendVerification() }
        viewLifecycleOwner.lifecycleScope.launch {
            val contacts = repository.getEmergencyContacts()
            binding.edtEmail1.setText(contacts.getOrNull(0).orEmpty())
            binding.edtEmail2.setText(contacts.getOrNull(1).orEmpty())
            // The server only sends crash emails for verified accounts.
            binding.cardVerify.visibility = if (repository.isEmailVerified()) View.GONE else View.VISIBLE
        }
    }

    private fun save() {
        val emails = listOf(binding.edtEmail1, binding.edtEmail2).map { it.text.toString().trim() }
        val wrong = listOf(binding.edtEmail1, binding.edtEmail2).zip(emails)
            .firstOrNull { (_, email) -> email.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email).matches() }
        if (wrong != null) {
            wrong.first.error = getString(R.string.error_email_invalid)
            return
        }
        if (emails[1].isNotEmpty() && emails[1].equals(emails[0], ignoreCase = true)) {
            binding.edtEmail2.error = getString(R.string.error_email_duplicate)
            return
        }
        binding.btnSaveContacts.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                repository.saveEmergencyContacts(emails.filter { it.isNotEmpty() })
                Toast.makeText(requireContext(), R.string.contacts_saved, Toast.LENGTH_SHORT).show()
                parentFragmentManager.popBackStack()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), getString(R.string.save_error, e.message.orEmpty()), Toast.LENGTH_SHORT).show()
                binding.btnSaveContacts.isEnabled = true
            }
        }
    }

    private fun resendVerification() {
        binding.btnResendVerify.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            val sent = repository.sendVerificationEmail()
            Toast.makeText(
                requireContext(),
                if (sent) R.string.verify_email_sent else R.string.verify_email_failed,
                Toast.LENGTH_SHORT
            ).show()
            binding.btnResendVerify.isEnabled = true
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
