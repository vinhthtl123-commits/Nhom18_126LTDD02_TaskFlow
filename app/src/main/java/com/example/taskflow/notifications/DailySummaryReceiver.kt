package com.example.taskflow.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.taskflow.MainActivity
import com.example.taskflow.R
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper
import java.util.Calendar

class DailySummaryReceiver : BroadcastReceiver() {

    companion object {
        private const val CHANNEL_ID = "taskflow_daily_summary"
        private const val NOTIF_ID = 8901
    }

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = SharedPrefsManager(context)
        val userId = prefs.getEffectiveUserId()
        val tasks = TaskDatabaseHelper(context).getAllTasks(userId)

        val todayCal = Calendar.getInstance()
        val todayTasks = tasks.filter { t ->
            val tc = Calendar.getInstance().apply { timeInMillis = t.date }
            tc.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
                tc.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)
        }
        val done = todayTasks.count { it.isCompleted }
        val total = todayTasks.size

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Tổng kết cuối ngày 21:00", NotificationManager.IMPORTANCE_HIGH)
            )
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context, NOTIF_ID, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val body = if (prefs.isAiRoastMode()) {
            "21:00 rồi! Hôm nay mới xong $done/$total việc, vào nghe AI tổng kết & chấm điểm ngay!"
        } else {
            "Tổng kết 21:00: Bạn đã hoàn thành $done/$total việc hôm nay. Chạm để nghe AI nhận xét."
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_taskflow_logo)
            .setContentTitle("📊 Tổng kết cuối ngày từ TaskFlow AI")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        nm.notify(NOTIF_ID, notif)
    }
}
