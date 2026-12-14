package com.example.taskflow.ui.auth

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.databinding.ActivityForgotPasswordBinding

class ForgotPasswordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityForgotPasswordBinding
    private lateinit var dbHelper: TaskDatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityForgotPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = TaskDatabaseHelper(this)

        binding.ivBack.setOnClickListener {
            finish()
        }

        binding.btnResetPassword.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            if (email.isEmpty() || !email.contains("@")) {
                binding.tilEmail.error = "Vui lòng nhập email hợp lệ"
                return@setOnClickListener
            } else {
                binding.tilEmail.error = null
            }

            val user = dbHelper.getUserByEmail(email)
            if (user != null) {
                Toast.makeText(this, "Đã gửi hướng dẫn khôi phục mật khẩu tới $email", Toast.LENGTH_LONG).show()
                finish()
            } else {
                Toast.makeText(this, "Không tìm thấy tài khoản với email này!", Toast.LENGTH_LONG).show()
            }
        }
    }
}
