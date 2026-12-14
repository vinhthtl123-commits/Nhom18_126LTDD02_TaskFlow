package com.example.taskflow.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.taskflow.R
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.databinding.ActivityPomodoroBinding

class PomodoroActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPomodoroBinding
    private lateinit var dbHelper: TaskDatabaseHelper
    private lateinit var prefsManager: SharedPrefsManager
    private var timer: CountDownTimer? = null
    private var isRunning = false
    private val totalDurationMillis = 25 * 60 * 1000L
    private var remainingMillis = (24 * 60 + 59) * 1000L
    private var sessionNumber = 2

    private var totalFocusedSeconds = 0
    private var unclaimedSeconds = 0
    private var sessionEarnedPoints = 0
    private var taskTitleLabel = "Tập trung"

    companion object {
        private const val SECONDS_PER_POINT = 30 // +1 điểm mỗi 30 giây (+2 điểm/phút)
        private const val FULL_SESSION_BONUS = 10
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPomodoroBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = TaskDatabaseHelper(this)
        prefsManager = SharedPrefsManager(this)

        val fullTitle = intent.getStringExtra("TASK_TITLE") ?: "Hoàn thành Báo cáo II – Lập trình DTDĐ"
        taskTitleLabel = fullTitle
        val category = intent.getStringExtra("TASK_CATEGORY") ?: "Học tập"
        if (fullTitle.contains("–")) {
            binding.tvFocusTitle.text = fullTitle.substringBefore("–").trim()
            binding.tvFocusSubtitle.text = fullTitle.substringAfter("–").trim()
        } else {
            binding.tvFocusTitle.text = fullTitle
        }
        binding.tvFocusCategory.text = "$category · Đang làm"

        binding.focusCircularRing.apply {
            showOuterHalo = true
            strokeWidthDp = 9.5f
            progressColor = Color.parseColor("#A5B4FC")
            trackColor = Color.parseColor("#26FFFFFF")
            progress = 0.96f
        }

        updatePointsBadge()
        startTimer()

        binding.btnBackFocus.setOnClickListener {
            saveUnclaimedFocusPoints(showToast = true)
            finish()
        }

        binding.btnFocusMore.setOnClickListener {
            startActivity(Intent(this, WidgetPreviewActivity::class.java))
        }

        binding.btnStart.setOnClickListener {
            if (isRunning) {
                pauseTimer()
            } else {
                startTimer()
            }
        }

        binding.btnResetTimer.setOnClickListener {
            saveUnclaimedFocusPoints(showToast = true)
            timer?.cancel()
            remainingMillis = totalDurationMillis
            binding.tvTimer.text = "25:00"
            binding.focusCircularRing.progress = 1.0f
            isRunning = false
            binding.tvStartPauseLabel.text = "Tiếp tục"
            binding.ivPlayPause.setImageResource(R.drawable.ic_play)
            binding.ivPlayPause.setColorFilter(Color.parseColor("#4F46E5"))
        }

        binding.btnSkipSession.setOnClickListener {
            saveUnclaimedFocusPoints(showToast = true)
            sessionNumber = if (sessionNumber < 4) sessionNumber + 1 else 1
            binding.tvSessionLabel.text = "Phiên $sessionNumber/4"
            timer?.cancel()
            remainingMillis = totalDurationMillis
            startTimer()
        }
    }

    private fun startTimer() {
        isRunning = true
        binding.tvStartPauseLabel.text = "Tạm dừng"
        binding.ivPlayPause.setImageResource(R.drawable.ic_pause)
        binding.ivPlayPause.clearColorFilter()

        timer?.cancel()
        timer = object : CountDownTimer(remainingMillis, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                remainingMillis = millisUntilFinished
                val minutes = millisUntilFinished / 1000 / 60
                val seconds = millisUntilFinished / 1000 % 60
                binding.tvTimer.text = String.format("%02d:%02d", minutes, seconds)
                binding.focusCircularRing.progress = (millisUntilFinished.toFloat() / totalDurationMillis).coerceIn(0.05f, 0.97f)

                totalFocusedSeconds++
                unclaimedSeconds++
                if (unclaimedSeconds >= SECONDS_PER_POINT) {
                    saveUnclaimedFocusPoints(showToast = true)
                } else {
                    updatePointsBadge()
                }
            }

            override fun onFinish() {
                saveUnclaimedFocusPoints(showToast = false)
                awardCompletionBonus()
                remainingMillis = totalDurationMillis
                binding.tvTimer.text = "25:00"
                binding.tvStartPauseLabel.text = "Bắt đầu"
                isRunning = false
            }
        }.start()
    }

    private fun pauseTimer() {
        timer?.cancel()
        isRunning = false
        saveUnclaimedFocusPoints(showToast = true)
        binding.tvStartPauseLabel.text = "Tiếp tục"
        binding.ivPlayPause.setImageResource(R.drawable.ic_play)
        binding.ivPlayPause.setColorFilter(Color.parseColor("#4F46E5"))
    }

    private fun saveUnclaimedFocusPoints(showToast: Boolean) {
        val pts = unclaimedSeconds / SECONDS_PER_POINT
        if (pts <= 0) return
        unclaimedSeconds %= SECONDS_PER_POINT
        val email = prefsManager.getLoggedInUserEmail().ifBlank { "vu@taskflow.com" }
        val ok = dbHelper.addPointTransaction(
            userEmail = email,
            points = pts,
            source = "focus",
            description = "Tập trung ${totalFocusedSeconds}s: $taskTitleLabel"
        )
        if (ok) {
            sessionEarnedPoints += pts
            updatePointsBadge()
            if (showToast) {
                Toast.makeText(this, "⭐ +$pts điểm tập trung đã cộng vào bảng xếp hạng!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun awardCompletionBonus() {
        val email = prefsManager.getLoggedInUserEmail().ifBlank { "vu@taskflow.com" }
        val ok = dbHelper.addPointTransaction(
            userEmail = email,
            points = FULL_SESSION_BONUS,
            source = "focus",
            description = "Hoàn thành phiên tập trung 25 phút: $taskTitleLabel"
        )
        if (ok) {
            sessionEarnedPoints += FULL_SESSION_BONUS
            updatePointsBadge()
            Toast.makeText(this, "🎉 Hoàn thành phiên! Nhận thưởng +$FULL_SESSION_BONUS điểm!", Toast.LENGTH_LONG).show()
        }
    }

    private fun updatePointsBadge() {
        val nextSec = SECONDS_PER_POINT - unclaimedSeconds
        binding.tvFocusPointsBadge.text = "⭐ +$sessionEarnedPoints điểm (còn ${nextSec}s +1đ)"
    }

    override fun onDestroy() {
        super.onDestroy()
        timer?.cancel()
        saveUnclaimedFocusPoints(showToast = false)
    }
}
