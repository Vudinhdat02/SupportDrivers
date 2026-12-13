// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.account

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.example.dmsapplication.R
import com.example.dmsapplication.databinding.FragmentSettingBinding
import com.example.dmsapplication.ui.account.language.AppLanguage
import com.example.dmsapplication.ui.auth.onboarding.OnboardingActivity
import com.example.dmsapplication.ui.account.info.AppInfoFragment
import com.example.dmsapplication.ui.account.contact.ContactSettingsFragment
import com.example.dmsapplication.ui.account.password.ChangePasswordFragment
import com.example.dmsapplication.ui.account.profile.ProfileFragment
import com.example.dmsapplication.ui.account.terms.TermsOfServiceFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
class AccountFragment : Fragment() {
    private var _binding: FragmentSettingBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: AccountViewModel
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingBinding.inflate(inflater, container, false)
        return binding.root
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(this)[AccountViewModel::class.java]
        setupListeners()
        binding.tvLanguageValue.text = languageName(AppLanguage.current())
    }
    private fun setupListeners() {
        binding.btnProfile.setOnClickListener {
            navigateTo(ProfileFragment())
        }
        binding.btnChangePassword.setOnClickListener {
            navigateTo(ChangePasswordFragment())
        }
        binding.btnInfoApp.setOnClickListener {
            navigateTo(AppInfoFragment())
        }
        binding.btnPrivacyPolicy.setOnClickListener {
            navigateTo(TermsOfServiceFragment())
        }
        binding.btnSendAlert.setOnClickListener {
            navigateTo(ContactSettingsFragment())
        }
        binding.btnLogout.setOnClickListener {
            showLogoutDialog()
        }
        binding.btnLanguage.setOnClickListener {
            showLanguageDialog()
        }
    }
    private fun navigateTo(fragment: Fragment) {
        parentFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .addToBackStack(null)
            .commit()
    }
    private fun languageName(code: String): String = getString(
        if (code == AppLanguage.ENGLISH) R.string.language_english else R.string.language_vietnamese
    )

    private fun showLanguageDialog() {
        val codes = AppLanguage.supported
        val current = codes.indexOf(AppLanguage.current()).coerceAtLeast(0)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.language_title)
            .setSingleChoiceItems(codes.map { languageName(it) }.toTypedArray(), current) { dialog, which ->
                dialog.dismiss()
                if (which != current) AppLanguage.apply(codes[which])
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun showLogoutDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.setting_btnlogout)
            .setMessage(R.string.logout_confirm)
            .setCancelable(true)
            .setNegativeButton(R.string.common_cancel) { dialog, _ -> dialog.dismiss() }
            .setPositiveButton(R.string.setting_btnlogout) { _, _ -> performLogoutLogic() }
            .show()
    }
    private fun performLogoutLogic() {
        viewModel.logout()
        val prefs = requireContext().getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("is_first_run", true).apply()
        val intent = Intent(requireContext(), OnboardingActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        activity?.finish()
    }
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
