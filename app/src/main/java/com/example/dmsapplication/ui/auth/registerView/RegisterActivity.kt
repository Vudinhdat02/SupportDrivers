// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.auth.registerView

import com.example.dmsapplication.R
import android.app.DatePickerDialog
import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.dmsapplication.data.repository.AuthRepository
import com.example.dmsapplication.databinding.FragmentRegisterBinding
import java.util.*

class RegisterActivity : AppCompatActivity() {
    private lateinit var binding: FragmentRegisterBinding
    private lateinit var viewModel: RegisterViewModel
    private var selectedDate: Calendar? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = FragmentRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val repository = AuthRepository(this)
        val factory = RegisterViewModelFactory(repository)
        viewModel = ViewModelProvider(this, factory)[RegisterViewModel::class.java]
        setupEvents()
        observeData()
    }
    private fun setupEvents() {
        binding.tvLogin.setOnClickListener { finish() }
        binding.edtDob.setOnClickListener {
            val calendar = Calendar.getInstance()
            DatePickerDialog(this, { _, y, m, d ->
                val selected = Calendar.getInstance().apply { set(y, m, d) }
                if (selected.after(calendar)) {
                    Toast.makeText(this, R.string.error_dob_future, Toast.LENGTH_SHORT).show()
                } else {
                    selectedDate = selected
                    binding.edtDob.setText(String.format(Locale.getDefault(), "%02d/%02d/%d", d, m + 1, y))
                }
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
        }
        binding.btnRegister.setOnClickListener {
            val name  = binding.edtName.text.toString().trim()
            val email = binding.edtEmail.text.toString().trim()
            val pass  = binding.edtPassword.text.toString().trim()
            val dob   = binding.edtDob.text.toString().trim()
            if (name.isEmpty() || email.isEmpty() || pass.isEmpty() || selectedDate == null) {
                Toast.makeText(this, R.string.error_fill_all, Toast.LENGTH_SHORT).show()
                return@setOnClickListener 
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                binding.edtEmail.error = getString(R.string.error_email_invalid)
                binding.edtEmail.requestFocus()
                return@setOnClickListener 
            }
            if (pass.length < 6) {
                binding.edtPassword.error = getString(R.string.error_password_short)
                binding.edtPassword.requestFocus()
                return@setOnClickListener 
            }
            if (!checkIs18Plus(selectedDate!!)) {
                Toast.makeText(this, R.string.error_under_18, Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            android.util.Log.d("DMS_DEBUG", "Mọi thứ OK, bắt đầu gọi ViewModel để đăng ký...")
            viewModel.register(email, pass, name, dob)
        }
    }
    private fun observeData() {
        viewModel.registerSuccess.observe(this) { success ->
            if (success == true) {
                Toast.makeText(this, R.string.register_success, Toast.LENGTH_SHORT).show()
                finish()
            }
        }
        viewModel.errorMessage.observe(this) { error ->
            if (error != null) {
                val message = error.ifEmpty { getString(R.string.register_failed) }
                Toast.makeText(this, getString(R.string.error_with_message, message), Toast.LENGTH_LONG).show()
            }
        }
    }
    private fun checkIs18Plus(dob: Calendar): Boolean {
        val today = Calendar.getInstance()
        var age = today.get(Calendar.YEAR) - dob.get(Calendar.YEAR)
        if (today.get(Calendar.DAY_OF_YEAR) < dob.get(Calendar.DAY_OF_YEAR)) age--
        return age >= 18
    }
}
