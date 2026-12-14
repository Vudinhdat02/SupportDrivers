// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.account.info

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.dmsapplication.BuildConfig
import com.example.dmsapplication.R
import com.example.dmsapplication.ui.account.showHeader
import com.example.dmsapplication.databinding.FragmentAppInfoBinding

class AppInfoFragment : Fragment() {
    private var _binding: FragmentAppInfoBinding? = null
    private val binding get() = _binding!!
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAppInfoBinding.inflate(inflater, container, false)
        return binding.root
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.tvVersion.text = getString(R.string.app_version_format, BuildConfig.VERSION_NAME)
        showHeader(binding.header, R.string.app_info_label1)
        binding.btnContactGithub.setOnClickListener { openLink("https://github.com/Vudinhdat02") }
        binding.btnContactGmail.setOnClickListener { sendEmail() }
        binding.btnContactTiktok.setOnClickListener { openLink("https://www.tiktok.com/@datuav?lang=vi-VN") }
        binding.btnContactYoutube.setOnClickListener { openLink("https://www.youtube.com/@vudinhdat02") }
    }

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.no_app_for_link, Toast.LENGTH_SHORT).show()
        }
    }

    private fun sendEmail() {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$DEVELOPER_EMAIL")).apply {
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.contact_email_subject))
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(requireContext(), "Email: $DEVELOPER_EMAIL", Toast.LENGTH_LONG).show()
        }
    }

    private companion object {
        const val DEVELOPER_EMAIL = "vudinhdat02@gmail.com"
    }
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
