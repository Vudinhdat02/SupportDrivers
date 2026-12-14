// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.account.password

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.example.dmsapplication.R
import com.example.dmsapplication.databinding.FragmentChangePasswordBinding
import com.example.dmsapplication.ui.account.showHeader

class ChangePasswordFragment : Fragment() {
    private var _binding: FragmentChangePasswordBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ChangePasswordViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentChangePasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        showHeader(binding.header, R.string.change_password_label1)
        viewModel.changeSuccess.observe(viewLifecycleOwner) { success ->
            binding.btnChangePassword.isEnabled = true
            if (success) {
                Toast.makeText(requireContext(), R.string.change_password_success, Toast.LENGTH_SHORT).show()
                parentFragmentManager.popBackStack()
            }
        }
        viewModel.errorMessage.observe(viewLifecycleOwner) { error ->
            binding.btnChangePassword.isEnabled = true
            val message = if (error == ChangePasswordViewModel.WRONG_CURRENT_PASSWORD) {
                getString(R.string.change_password_wrong_current)
            } else {
                error
            }
            if (!message.isNullOrEmpty()) Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
        }
        binding.btnChangePassword.setOnClickListener { submit() }
    }

    private fun submit() {
        val current = binding.edtCurrentPassword.text.toString()
        val newPassword = binding.edtNewPassword.text.toString()
        val confirm = binding.edtConfirmPassword.text.toString()
        when {
            current.isBlank() || newPassword.isBlank() || confirm.isBlank() ->
                Toast.makeText(requireContext(), R.string.error_fill_all, Toast.LENGTH_SHORT).show()
            newPassword.length < 6 -> binding.edtNewPassword.error = getString(R.string.error_password_short)
            newPassword != confirm -> binding.edtConfirmPassword.error = getString(R.string.error_password_mismatch)
            else -> {
                binding.btnChangePassword.isEnabled = false
                viewModel.changePassword(current, newPassword)
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
