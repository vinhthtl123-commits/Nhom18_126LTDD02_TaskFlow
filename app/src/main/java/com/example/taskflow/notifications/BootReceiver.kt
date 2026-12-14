package com.example.taskflow.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = SharedPrefsManager(context)
            val userId = prefs.getLoggedInUserEmail().ifBlank { "default_user" }
            val tasks = TaskDatabaseHelper(context).getAllTasks(userId)
            for (task in tasks) {
                if (!task.isCompleted) {
                    EventReminderScheduler.scheduleTaskReminder(context, task)
                }
            }
        }
    }
}
