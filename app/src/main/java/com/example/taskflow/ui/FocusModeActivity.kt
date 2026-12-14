package com.example.taskflow.ui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import com.example.taskflow.R
import com.example.taskflow.data.AiVoiceSpeaker
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.databinding.ActivityFocusModeBinding
import java.util.Locale

class FocusModeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFocusModeBinding
    private lateinit var dbHelper: TaskDatabaseHelper
    private lateinit var prefsManager: SharedPrefsManager
    private var voiceSpeaker: AiVoiceSpeaker? = null

    private var timer: CountDownTimer? = null
    private var isRunning = false
    private var durationMinutes = 25
    private var remainingMillis = 25 * 60_000L
    private var focusedSeconds = 0
    private var unclaimedSeconds = 0
    private var earnedPoints = 0
    private var taskTitle = "Tập trung hoàn thành công việc"

    companion object {
        private const val GUARD_CHANNEL_ID = "taskflow_focus_guard"
        private const val GUARD_NOTIF_ID = 8801
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFocusModeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = TaskDatabaseHelper(this)
        prefsManager = SharedPrefsManager(this)
        voiceSpeaker = AiVoiceSpeaker(this)

        taskTitle = intent.getStringExtra("TASK_TITLE")?.takeIf { it.isNotBlank() }
            ?: "Hoàn thành công việc trọng tâm"
        binding.tvFocusModeTaskTitle.text = taskTitle

        binding.btnBackFocusMode.setOnClickListener {
            saveUnclaimedPoints()
            isRunning = false
            finish()
        }

        binding.btnDuration25.setOnClickListener {
            if (!isRunning) selectDuration(25)
        }
        binding.btnDuration45.setOnClickListener {
            if (!isRunning) selectDuration(45)
        }

        binding.btnFocusStartPause.setOnClickListener {
            if (isRunning) pauseTimer() else startTimer()
        }

        binding.btnFocusStop.setOnClickListener {
            stopAndResetTimer()
        }

        updateTimerText()
    }

    private fun selectDuration(mins: Int) {
        durationMinutes = mins
        remainingMillis = mins * 60_000L
        updateTimerText()
        if (mins == 25) {
            binding.btnDuration25.setBackgroundColor(getColor(R.color.primary))
            binding.btnDuration45.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        } else {
            binding.btnDuration45.setBackgroundColor(getColor(R.color.primary))
            binding.btnDuration25.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }
    }

    private fun startTimer() {
        isRunning = true
        binding.btnFocusStartPause.text = "⏸️ Tạm dừng"
        binding.tvAiGuardStatus.text = "🔴 AI ĐANG CANH CHỪNG — Cấm bấm Home!"
        timer?.cancel()
        timer = object : CountDownTimer(remainingMillis, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                remainingMillis = millisUntilFinished
                updateTimerText()
                focusedSeconds++
                unclaimedSeconds++
                if (unclaimedSeconds >= 30) {
                    saveUnclaimedPoints()
                }
            }

            override fun onFinish() {
                isRunning = false
                saveUnclaimedPoints()
                remainingMillis = durationMinutes * 60_000L
                updateTimerText()
                binding.btnFocusStartPause.text = "▶️ Bắt đầu Ép Làm"
                binding.tvAiGuardStatus.text = "✅ Hoàn thành phiên tập trung!"
                voiceSpeaker?.speak("Chúc mừng đại ca hoàn thành phiên $durationMinutes phút! Tạm tha cho nghỉ xíu đó.")
                Toast.makeText(this@FocusModeActivity, "🎉 Hoàn thành phiên Ép Làm!", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun pauseTimer() {
        timer?.cancel()
        isRunning = false
        saveUnclaimedPoints()
        binding.btnFocusStartPause.text = "▶️ Tiếp tục"
        binding.tvAiGuardStatus.text = "⏸️ Đã tạm dừng (Tạm tắt AI canh)"
    }

    private fun stopAndResetTimer() {
        timer?.cancel()
        isRunning = false
        saveUnclaimedPoints()
        remainingMillis = durationMinutes * 60_000L
        updateTimerText()
        binding.btnFocusStartPause.text = "▶️ Bắt đầu Ép Làm"
        binding.tvAiGuardStatus.text = "👁️ AI đang canh chừng — Thoát app là bị chửi!"
        Toast.makeText(this, "Đã dừng phiên tập trung.", Toast.LENGTH_SHORT).show()
    }

    private fun updateTimerText() {
        val m = remainingMillis / 1000 / 60
        val s = remainingMillis / 1000 % 60
        binding.tvFocusModeTimer.text = String.format(Locale.getDefault(), "%02d:%02d", m, s)
    }

    private fun saveUnclaimedPoints() {
        val pts = unclaimedSeconds / 30
        if (pts <= 0) return
        unclaimedSeconds %= 30
        val email = prefsManager.getEffectiveUserId()
        if (dbHelper.addPointTransaction(email, pts, "focus", "Ép làm ${focusedSeconds}s: $taskTitle")) {
            earnedPoints += pts
            binding.tvFocusModePoints.text = "⭐ +$earnedPoints điểm (1đ / 30s)"
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isRunning && !isFinishing) {
            triggerAntiDistractionAlert()
        }
    }

    private fun triggerAntiDistractionAlert() {
        val roastMsg = listOf(
            "Ê, mới tập trung được vài phút đã trốn đi lướt mạng rồi à? Quay lại làm việc ngay!",
            "Tui thấy bạn vừa bấm Home trốn việc rồi nha! Quay lại làm $taskTitle lẹ lên!",
            "Bỏ điện thoại xuống quay lại làm nốt $taskTitle đi, đừng để tui nhắc lần hai!"
        ).random()

        voiceSpeaker?.speak(roastMsg)
        sendGuardNotification(roastMsg)
    }

    private fun sendGuardNotification(message: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(GUARD_CHANNEL_ID) == null) {
            val ch = NotificationChannel(GUARD_CHANNEL_ID, "AI Canh Chừng Tập Trung", NotificationManager.IMPORTANCE_HIGH)
            nm.createNotificationChannel(ch)
        }
        val returnIntent = Intent(this, FocusModeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this, 8801, returnIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, GUARD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_taskflow_logo)
            .setContentTitle("🚨 Trốn việc hả?! Quay lại ngay!")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        nm.notify(GUARD_NOTIF_ID, notif)
    }

    override fun onDestroy() {
        super.onDestroy()
        timer?.cancel()
        saveUnclaimedPoints()
        voiceSpeaker?.shutdown()
    }
}
