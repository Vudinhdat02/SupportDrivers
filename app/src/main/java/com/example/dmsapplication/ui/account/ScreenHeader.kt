// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.account

import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import com.example.dmsapplication.databinding.ViewScreenHeaderBinding

/** Sets the title of a sub screen and makes its back arrow close it. */
fun Fragment.showHeader(header: ViewScreenHeaderBinding, @StringRes title: Int) {
    header.tvHeaderTitle.setText(title)
    header.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
}
