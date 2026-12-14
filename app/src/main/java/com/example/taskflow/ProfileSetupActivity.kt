package com.example.taskflow

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.example.taskflow.data.AvatarHelper
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.databinding.ActivityProfileSetupBinding

class ProfileSetupActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileSetupBinding
    private var selectedAvatarIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val prefsManager = SharedPrefsManager(this)
        selectedAvatarIndex = prefsManager.getAvatarIndex()
        val savedName = prefsManager.getUserName()
        if (!savedName.isNullOrBlank()) {
            binding.etUserName.setText(savedName)
            binding.etUserName.setSelection(savedName.length)
        }

        val slots = listOf(
            binding.avatarSlot0,
            binding.avatarSlot1,
            binding.avatarSlot2,
            binding.avatarSlot3,
            binding.avatarSlot4,
            binding.avatarSlot5
        )

        fun updateAvatarSelection(index: Int) {
            selectedAvatarIndex = index
            binding.ivSelectedAvatar.setImageResource(AvatarHelper.getAvatarRes(index))
            slots.forEachIndexed { i, frame ->
                frame.setBackgroundResource(if (i == index) R.drawable.bg_avatar_ring_selected else 0)
            }
        }

        updateAvatarSelection(selectedAvatarIndex)

        slots.forEachIndexed { index, frame ->
            frame.setOnClickListener {
                updateAvatarSelection(index)
            }
        }

        binding.etUserName.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.ivValidCheck.visibility = if (s.isNullOrBlank()) View.INVISIBLE else View.VISIBLE
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnBack.setOnClickListener {
            if (isTaskRoot) {
                startActivity(Intent(this, OnboardingActivity::class.java))
            }
            finish()
        }

        binding.btnSaveProfile.setOnClickListener {
            val userName = binding.etUserName.text.toString().trim().ifEmpty { "Người dùng TaskFlow" }
            prefsManager.saveUserName(userName)
            prefsManager.saveAvatarIndex(selectedAvatarIndex)
            prefsManager.saveIsOnboardingCompleted(true)

            val intent = if (prefsManager.isLoggedIn()) {
                Intent(this, MainActivity::class.java)
            } else {
                Intent(this, com.example.taskflow.ui.auth.LoginActivity::class.java)
            }
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(intent)
            finish()
        }
    }
}
