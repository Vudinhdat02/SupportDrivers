// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.auth.onboarding

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.dmsapplication.databinding.FragmentOnboardingBinding
import com.example.dmsapplication.ui.HomeActivity
import com.example.dmsapplication.ui.auth.loginView.LoginActivity
import com.google.firebase.auth.FirebaseAuth

class OnboardingActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        when {
            FirebaseAuth.getInstance().currentUser != null -> return openAndFinish(HomeActivity::class.java)
            !prefs.getBoolean("is_first_run", true) -> return openAndFinish(LoginActivity::class.java)
        }

        enableEdgeToEdge()
        val binding = FragmentOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            view.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }
        binding.btnStart.setOnClickListener {
            prefs.edit { putBoolean("is_first_run", false) }
            openAndFinish(LoginActivity::class.java)
        }
    }

    private fun openAndFinish(screen: Class<*>) {
        startActivity(Intent(this, screen))
        finish()
    }
}
