package com.example.taskflow.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.example.taskflow.MainActivity
import com.example.taskflow.R
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.Task
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.data.TaskRepository
import com.example.taskflow.notifications.EventReminderScheduler
import java.util.Calendar

class TaskFlowWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE_TASK = "com.example.taskflow.ACTION_WIDGET_TOGGLE_TASK"
        const val ACTION_REFRESH = "com.example.taskflow.ACTION_WIDGET_REFRESH"
        const val EXTRA_TASK_ID = "EXTRA_WIDGET_TASK_ID"

        fun updateAllWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TaskFlowWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, TaskFlowWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE_TASK -> {
                val taskId = intent.getIntExtra(EXTRA_TASK_ID, -1)
                if (taskId > 0) {
                    val db = TaskDatabaseHelper(context)
                    val task = db.getTaskById(taskId)
                    if (task != null) {
                        task.isCompleted = true
                        task.status = "Hoàn thành"
                        db.updateTask(task)
                        EventReminderScheduler.cancelReminder(context, taskId)
                        val userId = SharedPrefsManager(context).getEffectiveUserId()
                        TaskRepository.getInstance(context).refreshTasks(userId)
                    }
                    updateAllWidgets(context)
                }
            }
            ACTION_REFRESH -> {
                updateAllWidgets(context)
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = SharedPrefsManager(context)
        val userId = prefs.getEffectiveUserId()
        val allTasks = TaskDatabaseHelper(context).getAllTasks(userId)

        val todayCal = Calendar.getInstance()
        fun isSameDay(millis: Long): Boolean {
            val tc = Calendar.getInstance().apply { timeInMillis = millis }
            return tc.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
                tc.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)
        }

        val todayTasks = allTasks.filter { isSameDay(it.date) }
        val doneCount = todayTasks.count { it.isCompleted }
        val totalCount = todayTasks.size
        val pct = if (totalCount > 0) (doneCount * 100 / totalCount) else 0

        val now = System.currentTimeMillis()
        val pendingTasks = allTasks.filter { !it.isCompleted }

        // Sort: (1) Upcoming today (soonest first) -> (2) High priority -> (3) Remaining
        val sortedTasks = pendingTasks.sortedWith(
            compareBy<Task>(
                { task ->
                    val startMillis = EventReminderScheduler.computeEventStartMillis(task)
                    if (isSameDay(task.date) && startMillis >= now) 0 else 1
                },
                { task ->
                    when (task.priority) {
                        "Cao" -> 0
                        "Trung bình" -> 1
                        else -> 2
                    }
                },
                { task -> task.date },
                { task -> task.time }
            )
        )

        val rowIds = listOf(R.id.widgetRow1, R.id.widgetRow2, R.id.widgetRow3, R.id.widgetRow4)
        val checkIds = listOf(R.id.btnWidgetCheck1, R.id.btnWidgetCheck2, R.id.btnWidgetCheck3, R.id.btnWidgetCheck4)
        val badgeIds = listOf(R.id.tvWidgetBadge1, R.id.tvWidgetBadge2, R.id.tvWidgetBadge3, R.id.tvWidgetBadge4)
        val titleIds = listOf(R.id.tvWidgetTask1, R.id.tvWidgetTask2, R.id.tvWidgetTask3, R.id.tvWidgetTask4)
        val timeIds = listOf(R.id.tvWidgetTime1, R.id.tvWidgetTime2, R.id.tvWidgetTime3, R.id.tvWidgetTime4)

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_today_tasks)

            views.setTextViewText(R.id.tvWidgetRatio, "$doneCount/$totalCount")
            views.setProgressBar(R.id.pbWidgetProgress, 100, pct, false)

            if (sortedTasks.isEmpty()) {
                views.setViewVisibility(R.id.tvWidgetEmpty, View.VISIBLE)
                rowIds.forEach { views.setViewVisibility(it, View.GONE) }
            } else {
                views.setViewVisibility(R.id.tvWidgetEmpty, View.GONE)
                for (i in 0 until 4) {
                    val task = sortedTasks.getOrNull(i)
                    if (task == null) {
                        views.setViewVisibility(rowIds[i], View.GONE)
                        continue
                    }
                    views.setViewVisibility(rowIds[i], View.VISIBLE)
                    views.setTextViewText(titleIds[i], task.title)
                    views.setTextViewText(timeIds[i], task.time)

                    val startMillis = EventReminderScheduler.computeEventStartMillis(task)
                    val isUrgentSoon = isSameDay(task.date) && startMillis in now..(now + 2 * 60 * 60_000L)
                    val isHighPrio = task.priority == "Cao"

                    when {
                        isUrgentSoon -> {
                            views.setInt(rowIds[i], "setBackgroundResource", R.drawable.bg_widget_urgent_card)
                            views.setTextViewText(badgeIds[i], "🔥 GẤP · SẮP ĐẾN GIỜ")
                            views.setTextColor(badgeIds[i], Color.parseColor("#DC2626"))
                            views.setTextColor(timeIds[i], Color.parseColor("#DC2626"))
                        }
                        isHighPrio -> {
                            views.setInt(rowIds[i], "setBackgroundResource", R.drawable.bg_widget_urgent_card)
                            views.setTextViewText(badgeIds[i], "⚠️ ƯU TIÊN CAO")
                            views.setTextColor(badgeIds[i], Color.parseColor("#D97706"))
                            views.setTextColor(timeIds[i], Color.parseColor("#D97706"))
                        }
                        else -> {
                            views.setInt(rowIds[i], "setBackgroundResource", R.drawable.bg_widget_normal_card)
                            views.setTextViewText(badgeIds[i], "📌 ${task.category}")
                            views.setTextColor(badgeIds[i], Color.parseColor("#4F46E5"))
                            views.setTextColor(timeIds[i], Color.parseColor("#374151"))
                        }
                    }

                    val toggleIntent = Intent(context, TaskFlowWidgetProvider::class.java).apply {
                        action = ACTION_TOGGLE_TASK
                        putExtra(EXTRA_TASK_ID, task.id)
                    }
                    val togglePending = PendingIntent.getBroadcast(
                        context, 100 + i, toggleIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(checkIds[i], togglePending)

                    val detailIntent = Intent(context, TaskDetailActivity::class.java).apply {
                        putExtra("TASK_ID", task.id)
                    }
                    val detailPending = PendingIntent.getActivity(
                        context, 200 + i, detailIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(rowIds[i], detailPending)
                }
            }

            val mainPending = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetRoot, mainPending)

            val addPending = PendingIntent.getActivity(
                context, 1, Intent(context, AddTaskActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btnWidgetAdd, addPending)

            val aiPending = PendingIntent.getActivity(
                context, 2, Intent(context, AiQuickAddActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btnWidgetMic, aiPending)
            views.setOnClickPendingIntent(R.id.btnWidgetFooterMic, aiPending)

            val refreshIntent = Intent(context, TaskFlowWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPending = PendingIntent.getBroadcast(
                context, 3, refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btnWidgetRefresh, refreshPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

// [Thinh876] Cap nhat tien ich man hinh chinh Home Screen Widget
