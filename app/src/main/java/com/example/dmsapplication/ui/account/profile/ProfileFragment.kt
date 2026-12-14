// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.account.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.example.dmsapplication.R
import com.example.dmsapplication.databinding.FragmentProfileBinding
import com.example.dmsapplication.ui.account.showHeader
import com.google.android.material.datepicker.MaterialDatePicker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class ProfileFragment : Fragment() {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProfileViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        showHeader(binding.header, R.string.profile_label1)
        viewModel.profile.observe(viewLifecycleOwner) { profile ->
            binding.tvProfileName.text = profile.name
            binding.tvProfileEmail.text = profile.email
            binding.tvAvatar.text = profile.name.firstOrNull()?.uppercase().orEmpty()
            if (binding.edtName.text.isNullOrEmpty()) binding.edtName.setText(profile.name)
            if (binding.edtDob.text.isNullOrEmpty()) binding.edtDob.setText(profile.dob)
            binding.edtEmail.setText(profile.email)
        }
        viewModel.saved.observe(viewLifecycleOwner) { saved ->
            binding.btnSave.isEnabled = true
            if (saved) {
                Toast.makeText(requireContext(), R.string.update_success, Toast.LENGTH_SHORT).show()
                parentFragmentManager.popBackStack()
            }
        }
        viewModel.error.observe(viewLifecycleOwner) { message ->
            binding.btnSave.isEnabled = true
            if (!message.isNullOrEmpty()) Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
        }
        binding.edtDob.setOnClickListener { pickBirthday() }
        binding.btnSave.setOnClickListener { save() }
    }

    private fun pickBirthday() {
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.profile_label3)
            .build()
        picker.addOnPositiveButtonClickListener { millis ->
            val format = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            // The picker returns midnight UTC, so the date is read in UTC to avoid showing the day before.
            format.timeZone = TimeZone.getTimeZone("UTC")
            binding.edtDob.setText(format.format(Date(millis)))
        }
        picker.show(childFragmentManager, "birthday")
    }

    private fun save() {
        val name = binding.edtName.text.toString().trim()
        if (name.isEmpty()) {
            binding.edtName.error = getString(R.string.error_name_empty)
            return
        }
        binding.btnSave.isEnabled = false
        viewModel.save(name, binding.edtDob.text.toString().trim())
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
