/**
 * Màn hình xác thực người dùng TaskFlow (Đăng nhập tài khoản, Google Sign-In và chế độ Khách).
 */
package com.example.taskflow.ui.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.example.taskflow.BuildConfig
import com.example.taskflow.MainActivity
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.data.User
import com.example.taskflow.databinding.ActivityLoginBinding
import com.example.taskflow.ui.admin.AdminActivity
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var dbHelper: TaskDatabaseHelper
    private lateinit var prefsManager: SharedPrefsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = TaskDatabaseHelper(this)
        prefsManager = SharedPrefsManager(this)

        binding.btnLogin.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            if (email.isEmpty()) {
                binding.tilEmail.error = "Vui lòng nhập email"
                return@setOnClickListener
            } else {
                binding.tilEmail.error = null
            }

            if (password.isEmpty()) {
                binding.tilPassword.error = "Vui lòng nhập mật khẩu"
                return@setOnClickListener
            } else {
                binding.tilPassword.error = null
            }

            val user = dbHelper.loginUser(email, password)
            if (user != null) {
                if (user.isLocked) {
                    Toast.makeText(this, "Tài khoản của bạn đã bị khóa bởi Admin!", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                val displayName = user.name.ifBlank { user.email.substringBefore("@") }
                prefsManager.saveUserSession(user.email, displayName, user.role)
                prefsManager.saveUserName(displayName)
                prefsManager.saveUserPhotoUrl("")
                prefsManager.saveIsGuest(false)
                prefsManager.saveAvatarIndex(user.avatarIndex)
                prefsManager.saveIsOnboardingCompleted(true)
                Toast.makeText(this, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show()
                if (user.role == "admin") {
                    startActivity(Intent(this, AdminActivity::class.java))
                } else {
                    startActivity(Intent(this, MainActivity::class.java))
                }
                finish()
            } else {
                Toast.makeText(this, "Email hoặc mật khẩu không chính xác!", Toast.LENGTH_LONG).show()
            }
        }

        binding.btnGoogleSignIn.setOnClickListener {
            startGoogleSignIn()
        }

        binding.btnGuestMode.setOnClickListener {
            enterGuestMode()
        }

        binding.tvForgotPassword.setOnClickListener {
            startActivity(Intent(this, ForgotPasswordActivity::class.java))
        }

        binding.tvRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun startGoogleSignIn() {
        val clientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        if (clientId.isBlank() || clientId == "YOUR_WEB_CLIENT_ID_HERE") {
            showGoogleDemoAccountPicker()
            return
        }

        val credentialManager = CredentialManager.create(this)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        lifecycleScope.launch {
            try {
                val result = credentialManager.getCredential(
                    request = request,
                    context = this@LoginActivity
                )
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                    val email = googleCred.id
                    val displayName = googleCred.displayName ?: email.substringBefore("@")
                    val photoUrl = googleCred.profilePictureUri?.toString() ?: ""

                    if (dbHelper.getUserByEmail(email) == null) {
                        dbHelper.registerUser(User(email = email, name = displayName, password = "", avatarIndex = 1))
                    }
                    prefsManager.saveUserSession(email, displayName, "user")
                    prefsManager.saveUserName(displayName)
                    prefsManager.saveUserPhotoUrl(photoUrl)
                    prefsManager.saveIsGuest(false)
                    prefsManager.saveAvatarIndex(1)
                    prefsManager.saveIsOnboardingCompleted(true)

                    Toast.makeText(this@LoginActivity, "Xin chào, $displayName!", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                    finish()
                }
            } catch (e: GetCredentialException) {
                Toast.makeText(
                    this@LoginActivity,
                    "Đăng nhập Google thất bại: ${e.localizedMessage ?: "Vui lòng thử lại"}",
                    Toast.LENGTH_LONG
                ).show()
            } catch (e: Exception) {
                Toast.makeText(this@LoginActivity, "Lỗi: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showGoogleDemoAccountPicker() {
        val accounts = listOf(
            Triple("Huỳnh Công Vũ", "vu@taskflow.com", 0),
            Triple("Nguyễn Quốc Thịnh", "thinh@taskflow.com", 1),
            Triple("Trần Minh Anh", "minh@taskflow.com", 2)
        )
        val labels = accounts.map { "${it.first} (${it.second})" } + "➕ Nhập Gmail khác..."
        AlertDialog.Builder(this)
            .setTitle("Chọn tài khoản Google")
            .setItems(labels.toTypedArray()) { _, which ->
                if (which < accounts.size) {
                    val (name, email, avatar) = accounts[which]
                    completeGoogleDemoLogin(email, name, avatar)
                } else {
                    val etEmail = android.widget.EditText(this).apply {
                        hint = "Nhập địa chỉ Gmail (vd: ban@gmail.com)"
                        inputType = android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                    }
                    val box = android.widget.LinearLayout(this).apply {
                        setPadding(48, 24, 48, 12)
                        addView(etEmail)
                    }
                    AlertDialog.Builder(this)
                        .setTitle("Đăng nhập Gmail nhanh")
                        .setView(box)
                        .setPositiveButton("Tiếp tục") { _, _ ->
                            val raw = etEmail.text.toString().trim().lowercase()
                            if (raw.isEmpty() || !raw.contains("@")) {
                                Toast.makeText(this, "Email không hợp lệ!", Toast.LENGTH_SHORT).show()
                            } else {
                                val name = raw.substringBefore("@").replaceFirstChar { it.uppercase() }
                                completeGoogleDemoLogin(raw, name, 1)
                            }
                        }
                        .setNegativeButton("Hủy", null)
                        .show()
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun completeGoogleDemoLogin(email: String, displayName: String, avatarIndex: Int) {
        if (dbHelper.getUserByEmail(email) == null) {
            dbHelper.registerUser(User(email = email, name = displayName, password = "", avatarIndex = avatarIndex))
        }
        prefsManager.saveUserSession(email, displayName, "user")
        prefsManager.saveUserName(displayName)
        prefsManager.saveUserPhotoUrl("")
        prefsManager.saveIsGuest(false)
        prefsManager.saveAvatarIndex(avatarIndex)
        prefsManager.saveIsOnboardingCompleted(true)
        Toast.makeText(this, "Xin chào, $displayName!", Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun enterGuestMode() {
        val guestEmail = "vu@taskflow.com"
        val guestName = "Khách (Guest)"
        prefsManager.saveUserSession(guestEmail, guestName, "user")
        prefsManager.saveUserName(guestName)
        prefsManager.saveUserPhotoUrl("")
        prefsManager.saveIsGuest(true)
        prefsManager.saveAvatarIndex(0)
        prefsManager.saveIsOnboardingCompleted(true)
        Toast.makeText(this, "Đang dùng chế độ Khách (Guest)", Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
