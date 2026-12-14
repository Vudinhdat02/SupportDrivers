// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.account

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.edit
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.dmsapplication.R
import com.example.dmsapplication.alert.LockScreenAccess
import com.example.dmsapplication.databinding.FragmentAccountBinding
import com.example.dmsapplication.databinding.ViewAccountRowBinding
import com.example.dmsapplication.drive.DriveSettings
import com.example.dmsapplication.ui.account.contact.ContactSettingsFragment
import com.example.dmsapplication.ui.account.info.AppInfoFragment
import com.example.dmsapplication.ui.account.language.AppLanguage
import com.example.dmsapplication.ui.account.password.ChangePasswordFragment
import com.example.dmsapplication.ui.account.profile.ProfileFragment
import com.example.dmsapplication.ui.account.storage.StorageSettingsFragment
import com.example.dmsapplication.ui.account.terms.TermsOfServiceFragment
import com.example.dmsapplication.ui.account.theme.AppTheme
import com.example.dmsapplication.ui.auth.onboarding.OnboardingActivity
import com.example.dmsapplication.ui.calibration.CalibrationActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class AccountFragment : Fragment() {
    private var _binding: FragmentAccountBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AccountViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAccountBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.name.collect { name ->
                binding.tvName.text = name
                binding.tvAvatar.text = name.firstOrNull()?.uppercase().orEmpty()
            }
        }
        binding.cardProfile.setOnClickListener { open(ProfileFragment()) }
        setRow(binding.rowContacts, R.drawable.ic_mail, R.string.account_contacts) { open(ContactSettingsFragment()) }
        setRow(binding.rowCalibration, R.drawable.ic_person_face, R.string.account_calibration) {
            startActivity(Intent(requireContext(), CalibrationActivity::class.java))
        }
        setRow(binding.rowPhotos, R.drawable.ic_storage, R.string.account_photos) { open(StorageSettingsFragment()) }
        if (LockScreenAccess.needed) {
            binding.rowLockScreen.root.visibility = View.VISIBLE
            setRow(binding.rowLockScreen, R.drawable.ic_shield, R.string.account_lock_screen) {
                LockScreenAccess.explain(requireActivity())
            }
        }
        setRow(binding.rowLanguage, R.drawable.ic_globe, R.string.language_title) { showLanguageDialog() }
        setRow(binding.rowTheme, R.drawable.ic_theme, R.string.theme_title) { showThemeDialog() }
        setRow(binding.rowPassword, R.drawable.ic_key, R.string.account_password) { open(ChangePasswordFragment()) }
        setRow(binding.rowAbout, R.drawable.ic_info, R.string.account_about) { open(AppInfoFragment()) }
        setRow(binding.rowTerms, R.drawable.ic_doc, R.string.account_terms) { open(TermsOfServiceFragment()) }
        binding.btnLogout.setOnClickListener { confirmLogout() }
    }

    // Values can change on the sub screens, so they are read again each time the tab shows.
    override fun onResume() {
        super.onResume()
        showValues()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) showValues()
    }

    private fun showValues() {
        viewModel.refresh()
        binding.tvEmail.text = viewModel.email
        binding.rowLanguage.rowValue.text = languageName(AppLanguage.current())
        binding.rowTheme.rowValue.setText(AppTheme.saved(requireContext()).label)
        binding.rowPhotos.rowValue.setText(StorageSettingsFragment.labelOf(DriveSettings(requireContext()).photoStorage))
    }

    private fun setRow(row: ViewAccountRowBinding, @DrawableRes icon: Int, @StringRes title: Int, onClick: () -> Unit) {
        row.rowIcon.setImageResource(icon)
        row.rowTitle.setText(title)
        row.root.setOnClickListener { onClick() }
    }

    private fun open(screen: Fragment) {
        parentFragmentManager.beginTransaction()
            .hide(this)
            .add(R.id.fragment_container, screen)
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

    private fun showThemeDialog() {
        val themes = AppTheme.entries
        val current = themes.indexOf(AppTheme.saved(requireContext()))
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.theme_title)
            .setSingleChoiceItems(themes.map { getString(it.label) }.toTypedArray(), current) { dialog, which ->
                dialog.dismiss()
                if (which != current) AppTheme.choose(requireContext(), themes[which])
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.setting_btnlogout)
            .setMessage(R.string.logout_confirm)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.setting_btnlogout) { _, _ -> logout() }
            .show()
    }

    private fun logout() {
        viewModel.logout()
        requireContext().getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("is_first_run", true) }
        startActivity(
            Intent(requireContext(), OnboardingActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        activity?.finish()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
