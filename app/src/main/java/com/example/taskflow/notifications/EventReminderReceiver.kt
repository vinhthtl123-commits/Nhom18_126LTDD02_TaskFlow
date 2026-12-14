package com.example.taskflow.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.taskflow.R
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.ui.EventAlertActivity
import com.example.taskflow.ui.TaskFlowWidgetProvider

class EventReminderReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "taskflow_event_alerts"
        const val NOTIFICATION_ID = 7001
    }

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getIntExtra(EventReminderScheduler.EXTRA_TASK_ID, -1)
        val title = intent.getStringExtra(EventReminderScheduler.EXTRA_TITLE) ?: "Sự kiện sắp diễn ra"
        val priority = intent.getStringExtra(EventReminderScheduler.EXTRA_PRIORITY) ?: "Cao"
        val category = intent.getStringExtra(EventReminderScheduler.EXTRA_CATEGORY) ?: "Học tập"
        val eventMillis = intent.getLongExtra(
            EventReminderScheduler.EXTRA_EVENT_TIME,
            System.currentTimeMillis() + 5 * 60_000L
        )

        ensureChannel(context)

        val alertIntent = Intent(context, EventAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EventReminderScheduler.EXTRA_TASK_ID, taskId)
            putExtra(EventReminderScheduler.EXTRA_TITLE, title)
            putExtra(EventReminderScheduler.EXTRA_PRIORITY, priority)
            putExtra(EventReminderScheduler.EXTRA_CATEGORY, category)
            putExtra(EventReminderScheduler.EXTRA_EVENT_TIME, eventMillis)
        }

        val fullScreenPending = PendingIntent.getActivity(
            context,
            taskId.coerceAtLeast(7001),
            alertIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isRoast = SharedPrefsManager(context).isAiRoastMode()
        val notifTitle = if (isRoast) {
            listOf(
                "🔥 Ê dậy làm $title đi!",
                "⚡ Bỏ điện thoại xuống làm $title ngay!",
                "⏰ Nước đến chân rồi kìa: $title!"
            ).random()
        } else {
            "⏰ Sắp diễn ra: $title"
        }
        val notifBody = if (isRoast) {
            "Sắp trễ tới nơi rồi còn ngồi đấy! ($priority · $category)"
        } else {
            "Mức độ: $priority · $category — Bấm để xem chi tiết"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_taskflow_logo)
            .setContentTitle(notifTitle)
            .setContentText(notifBody)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
            .setContentIntent(fullScreenPending)
            .setFullScreenIntent(fullScreenPending, true)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, notification)

        // Also refresh Home Screen Widget to show highlighted upcoming event
        TaskFlowWidgetProvider.updateAllWidgets(context)

        // Attempt direct launch for unlocked foreground/home screen
        try {
            context.startActivity(alertIntent)
        } catch (_: Exception) {
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Cảnh báo sự kiện toàn màn hình",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Tự động bung màn hình cảnh báo khi sự kiện sắp diễn ra"
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(channel)
            }
        }
    }
}
