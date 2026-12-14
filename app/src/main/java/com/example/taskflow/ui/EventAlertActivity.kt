package com.example.taskflow.ui

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.taskflow.MainActivity
import com.example.taskflow.data.AiVoiceSpeaker
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.data.TaskRepository
import com.example.taskflow.databinding.ActivityEventAlertBinding
import com.example.taskflow.notifications.EventReminderReceiver
import com.example.taskflow.notifications.EventReminderScheduler
import java.util.Locale

class EventAlertActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEventAlertBinding
    private var timer: CountDownTimer? = null
    private var voiceSpeaker: AiVoiceSpeaker? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            km.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        binding = ActivityEventAlertBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val taskId = intent.getIntExtra(EventReminderScheduler.EXTRA_TASK_ID, -1)
        val title = intent.getStringExtra(EventReminderScheduler.EXTRA_TITLE) ?: "Sự kiện sắp diễn ra"
        val priority = intent.getStringExtra(EventReminderScheduler.EXTRA_PRIORITY) ?: "Cao"
        val category = intent.getStringExtra(EventReminderScheduler.EXTRA_CATEGORY) ?: "Học tập"
        val eventMillis = intent.getLongExtra(
            EventReminderScheduler.EXTRA_EVENT_TIME,
            System.currentTimeMillis() + 5 * 60_000L
        )

        val isRoast = SharedPrefsManager(this).isAiRoastMode()
        if (isRoast) {
            val roastMsg = listOf(
                "Ê dậy làm $title đi! Sắp trễ tới nơi rồi còn ngồi đấy!",
                "Bỏ điện thoại xuống làm $title ngay, đừng để tao phải nhắc lần 2!",
                "Lại nước đến chân mới nhảy à? Làm $title ngay kẻo toang!"
            ).random()
            binding.tvAlertEventTitle.text = roastMsg
            binding.tvAlertMeta.text = "🔥 $title · Ưu tiên: $priority · $category"
            binding.btnAlertStartNow.text = "🔥 Rồi rồi, đang làm đây"
            binding.btnAlertSnooze.text = "😴 Xin thêm 5 phút nữa thôi"
            binding.btnAlertMarkDone.text = "✅ Xong rồi nha đại ca"
            voiceSpeaker = AiVoiceSpeaker(this).also { it.speak(roastMsg) }
        } else {
            binding.tvAlertEventTitle.text = title
            binding.tvAlertMeta.text = "Ưu tiên: $priority · Danh mục: $category"
        }

        val remaining = (eventMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        timer = object : CountDownTimer(remaining, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val mins = millisUntilFinished / 1000 / 60
                val secs = millisUntilFinished / 1000 % 60
                binding.tvAlertCountdown.text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
            }

            override fun onFinish() {
                binding.tvAlertCountdown.text = "00:00"
            }
        }.start()

        binding.btnAlertStartNow.setOnClickListener {
            dismissNotification()
            val launch = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            startActivity(launch)
            finish()
        }

        binding.btnAlertSnooze.setOnClickListener {
            dismissNotification()
            EventReminderScheduler.scheduleSnooze5Minutes(
                this, taskId, title, priority, category, eventMillis + 5 * 60_000L
            )
            Toast.makeText(this, "⏳ Sẽ nhắc lại sau 5 phút!", Toast.LENGTH_SHORT).show()
            finish()
        }

        binding.btnAlertMarkDone.setOnClickListener {
            dismissNotification()
            if (taskId > 0) {
                val db = TaskDatabaseHelper(this)
                val task = db.getTaskById(taskId)
                if (task != null) {
                    task.isCompleted = true
                    task.status = "Hoàn thành"
                    db.updateTask(task)
                    val userId = SharedPrefsManager(this).getLoggedInUserEmail().ifBlank { "default_user" }
                    TaskRepository.getInstance(this).refreshTasks(userId)
                }
            }
            TaskFlowWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "✅ Đã đánh dấu hoàn thành!", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun dismissNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(EventReminderReceiver.NOTIFICATION_ID)
    }

    override fun onDestroy() {
        super.onDestroy()
        timer?.cancel()
        voiceSpeaker?.shutdown()
    }
}
