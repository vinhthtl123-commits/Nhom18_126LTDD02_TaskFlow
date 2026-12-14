package com.example.taskflow

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.databinding.ActivityOnboardingBinding

class OnboardingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOnboardingBinding
    private var currentStep = 0

    private val titles = listOf(
        "Sắp xếp công việc thật\ndễ dàng",
        "Lập lịch thông minh cùng\nTaskFlow AI",
        "Tập trung tối đa &\ntheo dõi tiến độ"
    )

    private val descriptions = listOf(
        "Tạo, sửa, xóa và theo dõi mọi công việc chỉ với\nvài chạm.",
        "Thêm nhanh bằng giọng nói, gợi ý độ ưu tiên và\ntự động sắp xếp thời gian biểu hợp lý.",
        "Kết hợp đồng hồ Pomodoro và biểu đồ thống kê\ntrực quan mỗi ngày."
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        updateStepUi()

        binding.btnSkip.setOnClickListener {
            completeOnboarding()
        }

        binding.btnStart.setOnClickListener {
            if (currentStep < 2) {
                currentStep++
                updateStepUi()
            } else {
                completeOnboarding()
            }
        }
    }

    private fun updateStepUi() {
        binding.tvTitle.text = titles[currentStep]
        binding.tvDescription.text = descriptions[currentStep]
        binding.tvNextLabel.text = if (currentStep == 2) "Bắt đầu" else "Tiếp tục"

        val density = resources.displayMetrics.density
        val activeColor = ContextCompat.getColor(this, R.color.primary)
        val inactiveColor = Color.parseColor("#CBD5E1")
        val dots = listOf(binding.dot1, binding.dot2, binding.dot3)

        dots.forEachIndexed { index, view ->
            val params = view.layoutParams
            params.width = ((if (index == currentStep) 24 else 6) * density).toInt()
            view.layoutParams = params
            view.backgroundTintList = ColorStateList.valueOf(if (index == currentStep) activeColor else inactiveColor)
        }
    }

    private fun completeOnboarding() {
        val prefsManager = SharedPrefsManager(this)
        prefsManager.saveIsOnboardingCompleted(true)
        val next = if (prefsManager.isLoggedIn()) {
            Intent(this, MainActivity::class.java)
        } else {
            Intent(this, com.example.taskflow.ui.auth.LoginActivity::class.java)
        }
        startActivity(next)
        finish()
    }
}
