package com.example.taskflow.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.taskflow.R
import com.example.taskflow.data.Task
import com.example.taskflow.ui.TaskDetailActivity

object StickyTaskNotificationHelper {

    private const val CHANNEL_ID = "taskflow_sticky_notes"
    private const val BASE_NOTIF_ID = 8000

    fun showStickyNotification(context: Context, task: Task) {
        if (task.id <= 0 || task.isCompleted) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Ghi chú ghim màn hình khóa",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Hiển thị công việc quan trọng ghim cố định trên thanh thông báo"
            }
            nm.createNotificationChannel(ch)
        }

        val detailIntent = Intent(context, TaskDetailActivity::class.java).apply {
            putExtra("TASK_ID", task.id)
        }
        val detailPending = PendingIntent.getActivity(
            context, BASE_NOTIF_ID + task.id, detailIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, StickyTaskActionReceiver::class.java).apply {
            action = StickyTaskActionReceiver.ACTION_COMPLETE_STICKY
            putExtra(StickyTaskActionReceiver.EXTRA_TASK_ID, task.id)
        }
        val donePending = PendingIntent.getBroadcast(
            context, BASE_NOTIF_ID + task.id, doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_taskflow_logo)
            .setContentTitle("📌 ${task.title}")
            .setContentText("⏰ Hạn: ${task.time} · Ưu tiên: ${task.priority}")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(detailPending)
            .addAction(0, "✅ Đã xong", donePending)
            .build()

        nm.notify(BASE_NOTIF_ID + task.id, notif)
    }

    fun cancelStickyNotification(context: Context, taskId: Int) {
        if (taskId <= 0) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(BASE_NOTIF_ID + taskId)
    }
}
