package com.example.taskflow.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.data.TaskRepository
import com.example.taskflow.ui.TaskFlowWidgetProvider

class StickyTaskActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_COMPLETE_STICKY = "com.example.taskflow.ACTION_COMPLETE_STICKY"
        const val EXTRA_TASK_ID = "EXTRA_STICKY_TASK_ID"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_COMPLETE_STICKY) return
        val taskId = intent.getIntExtra(EXTRA_TASK_ID, -1)
        if (taskId <= 0) return

        val db = TaskDatabaseHelper(context)
        val task = db.getTaskById(taskId)
        if (task != null) {
            task.isCompleted = true
            task.status = "Hoàn thành"
            db.updateTask(task)
            EventReminderScheduler.cancelReminder(context, taskId)
            StickyTaskNotificationHelper.cancelStickyNotification(context, taskId)
            val userId = SharedPrefsManager(context).getEffectiveUserId()
            TaskRepository.getInstance(context).refreshTasks(userId)
            TaskFlowWidgetProvider.updateAllWidgets(context)
            Toast.makeText(context, "✅ Đã hoàn thành: ${task.title}", Toast.LENGTH_SHORT).show()
        }
    }
}
