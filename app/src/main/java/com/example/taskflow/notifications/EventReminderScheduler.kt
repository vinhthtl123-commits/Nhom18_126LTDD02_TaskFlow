package com.example.taskflow.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.taskflow.data.Task
import java.util.Calendar

object EventReminderScheduler {

    const val EXTRA_TASK_ID = "EXTRA_TASK_ID"
    const val EXTRA_TITLE = "EXTRA_TITLE"
    const val EXTRA_PRIORITY = "EXTRA_PRIORITY"
    const val EXTRA_CATEGORY = "EXTRA_CATEGORY"
    const val EXTRA_EVENT_TIME = "EXTRA_EVENT_TIME"

    fun computeEventStartMillis(task: Task): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = task.date }
        val parts = task.time.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val min = parts.getOrNull(1)?.toIntOrNull() ?: 0
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, min)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun scheduleTaskReminder(context: Context, task: Task) {
        if (task.isCompleted) {
            cancelReminder(context, task.id)
            return
        }
        val eventMillis = computeEventStartMillis(task)
        val now = System.currentTimeMillis()
        if (eventMillis <= now) return

        val minutesBefore = if (task.hasReminder && task.reminderMinutes > 0) task.reminderMinutes else 5
        var triggerAt = eventMillis - minutesBefore * 60_000L
        if (triggerAt <= now) {
            triggerAt = now + 3_000L
        }

        scheduleExact(
            context = context,
            requestCode = task.id.coerceAtLeast(100),
            triggerAtMillis = triggerAt,
            taskId = task.id,
            title = task.title,
            priority = task.priority,
            category = task.category,
            eventMillis = eventMillis
        )
    }

    fun scheduleTestAlertIn5Seconds(context: Context) {
        val now = System.currentTimeMillis()
        scheduleExact(
            context = context,
            requestCode = 9999,
            triggerAtMillis = now + 5_000L,
            taskId = -1,
            title = "Báo cáo Đồ án TaskFlow (Demo)",
            priority = "Cao",
            category = "Học tập",
            eventMillis = now + 5 * 60_000L
        )
    }

    fun scheduleSnooze5Minutes(
        context: Context,
        taskId: Int,
        title: String,
        priority: String,
        category: String,
        eventMillis: Long
    ) {
        scheduleExact(
            context = context,
            requestCode = if (taskId > 0) taskId else 9998,
            triggerAtMillis = System.currentTimeMillis() + 5 * 60_000L,
            taskId = taskId,
            title = title,
            priority = priority,
            category = category,
            eventMillis = eventMillis
        )
    }

    private fun scheduleExact(
        context: Context,
        requestCode: Int,
        triggerAtMillis: Long,
        taskId: Int,
        title: String,
        priority: String,
        category: String,
        eventMillis: Long
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, EventReminderReceiver::class.java).apply {
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_PRIORITY, priority)
            putExtra(EXTRA_CATEGORY, category)
            putExtra(EXTRA_EVENT_TIME, eventMillis)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                alarmManager.canScheduleExactAlarms()
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }

        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (se: SecurityException) {
            android.util.Log.w("EventReminderScheduler", "Exact alarm denied, falling back: ${se.message}")
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } catch (_: Exception) {
            }
        } catch (e: Exception) {
            android.util.Log.w("EventReminderScheduler", "Failed to schedule alarm: ${e.message}")
        }
    }

    fun cancelReminder(context: Context, taskId: Int) {
        if (taskId <= 0) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, EventReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            taskId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
        }
    }

    fun scheduleDaily21hSummary(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, DailySummaryReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            8901,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 21)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }
        try {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pi
            )
        } catch (_: Exception) {
        }
    }
}
