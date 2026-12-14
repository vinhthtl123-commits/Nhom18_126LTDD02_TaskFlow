package com.example.taskflow.ui.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.taskflow.MainActivity
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.data.User
import com.example.taskflow.databinding.ActivityRegisterBinding

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var dbHelper: TaskDatabaseHelper
    private lateinit var prefsManager: SharedPrefsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = TaskDatabaseHelper(this)
        prefsManager = SharedPrefsManager(this)

        binding.btnRegister.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()
            val confirmPass = binding.etConfirmPassword.text.toString().trim()

            if (name.isEmpty()) {
                binding.tilName.error = "Vui lòng nhập họ tên"
                return@setOnClickListener
            } else {
                binding.tilName.error = null
            }

            if (email.isEmpty() || !email.contains("@")) {
                binding.tilEmail.error = "Email không hợp lệ"
                return@setOnClickListener
            } else {
                binding.tilEmail.error = null
            }

            if (password.length < 6) {
                binding.tilPassword.error = "Mật khẩu phải có ít nhất 6 ký tự"
                return@setOnClickListener
            } else {
                binding.tilPassword.error = null
            }

            if (password != confirmPass) {
                binding.tilConfirmPassword.error = "Mật khẩu xác nhận không khớp"
                return@setOnClickListener
            } else {
                binding.tilConfirmPassword.error = null
            }

            val newUser = User(email = email, name = name, password = password, avatarIndex = 0)
            val success = dbHelper.registerUser(newUser)
            if (success) {
                prefsManager.saveUserSession(email, name)
                prefsManager.saveAvatarIndex(0)
                prefsManager.saveIsOnboardingCompleted(true)
                Toast.makeText(this, "Đăng ký thành công!", Toast.LENGTH_SHORT).show()
                val intent = Intent(this, MainActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            } else {
                Toast.makeText(this, "Email này đã được đăng ký!", Toast.LENGTH_LONG).show()
            }
        }

        binding.tvLoginLink.setOnClickListener {
            finish()
        }
    }
}
