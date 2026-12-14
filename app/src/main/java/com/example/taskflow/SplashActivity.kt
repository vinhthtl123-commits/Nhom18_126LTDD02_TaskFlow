package com.example.taskflow

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.databinding.ActivitySplashBinding
import com.example.taskflow.ui.auth.LoginActivity

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val prefsManager = SharedPrefsManager(this)
        prefsManager.applySavedTheme()

        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        Handler(Looper.getMainLooper()).postDelayed({
            val intent = if (prefsManager.isOnboardingCompleted()) {
                if (prefsManager.isLoggedIn()) {
                    if (prefsManager.getUserRole() == "admin") {
                        Intent(this, com.example.taskflow.ui.admin.AdminActivity::class.java)
                    } else {
                        Intent(this, MainActivity::class.java)
                    }
                } else {
                    Intent(this, LoginActivity::class.java)
                }
            } else {
                Intent(this, OnboardingActivity::class.java)
            }
            startActivity(intent)
            finish()
        }, 1600)
    }
}
