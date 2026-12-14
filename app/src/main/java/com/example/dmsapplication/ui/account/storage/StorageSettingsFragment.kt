// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.account.storage

import android.os.Bundle
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.dmsapplication.R
import com.example.dmsapplication.data.repository.StatsRepository
import com.example.dmsapplication.databinding.FragmentStorageSettingsBinding
import com.example.dmsapplication.drive.DriveSettings
import com.example.dmsapplication.photos.PhotoStorage
import com.example.dmsapplication.ui.account.showHeader
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class StorageSettingsFragment : Fragment() {
    private var _binding: FragmentStorageSettingsBinding? = null
    private val binding get() = _binding!!
    private lateinit var settings: DriveSettings
    private lateinit var repository: StatsRepository

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentStorageSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        settings = DriveSettings(requireContext())
        repository = StatsRepository(requireContext())

        showHeader(binding.header, R.string.account_photos)
        binding.groupStorage.check(radioFor(settings.photoStorage))
        binding.groupStorage.setOnCheckedChangeListener { _, checkedId ->
            settings.photoStorage = when (checkedId) {
                R.id.radioPhone -> PhotoStorage.PHONE_ONLY
                R.id.radioBoth -> PhotoStorage.PHONE_AND_SERVER
                else -> PhotoStorage.SERVER_ONLY
            }
        }
        binding.btnDeleteAll.setOnClickListener { confirmDeleteAll() }
        showUsage()
    }

    private fun showUsage() {
        val size = Formatter.formatShortFileSize(requireContext(), repository.localPhotoBytes())
        binding.tvUsage.text = getString(R.string.storage_usage, size)
    }

    private fun confirmDeleteAll() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.storage_delete_all)
            .setMessage(R.string.storage_delete_confirm)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.storage_delete_all) { _, _ -> deleteAll() }
            .show()
    }

    private fun deleteAll() {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        binding.btnDeleteAll.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            withContext(Dispatchers.IO) { repository.deleteAllPhotos(userId) }
            Toast.makeText(requireContext(), R.string.storage_deleted, Toast.LENGTH_SHORT).show()
            binding.btnDeleteAll.isEnabled = true
            showUsage()
        }
    }

    private fun radioFor(storage: PhotoStorage): Int = when (storage) {
        PhotoStorage.PHONE_ONLY -> R.id.radioPhone
        PhotoStorage.PHONE_AND_SERVER -> R.id.radioBoth
        PhotoStorage.SERVER_ONLY -> R.id.radioServer
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    companion object {
        @StringRes
        fun labelOf(storage: PhotoStorage): Int = when (storage) {
            PhotoStorage.PHONE_ONLY -> R.string.storage_phone_short
            PhotoStorage.PHONE_AND_SERVER -> R.string.storage_both_short
            PhotoStorage.SERVER_ONLY -> R.string.storage_server_short
        }
    }
}
