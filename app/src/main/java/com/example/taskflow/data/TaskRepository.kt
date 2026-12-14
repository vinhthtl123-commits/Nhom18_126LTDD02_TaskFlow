package com.example.taskflow.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TaskRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val dbHelper = TaskDatabaseHelper(appContext)
    private val _tasksFlow = MutableStateFlow<List<Task>>(emptyList())
    val tasksFlow: StateFlow<List<Task>> = _tasksFlow.asStateFlow()

    companion object {
        @Volatile
        private var INSTANCE: TaskRepository? = null

        fun getInstance(context: Context): TaskRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TaskRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    fun refreshTasks(userId: String) {
        val effectiveUserId = userId.ifBlank { "default_user" }
        val tasks = dbHelper.getAllTasks(effectiveUserId)
        _tasksFlow.value = tasks
    }

    fun addTask(task: Task, userId: String) {
        val effectiveUserId = userId.ifBlank { "default_user" }
        task.userId = effectiveUserId
        dbHelper.insertTask(task)
        refreshTasks(effectiveUserId)
        com.example.taskflow.ui.TaskFlowWidgetProvider.updateAllWidgets(appContext)
    }

    fun updateTask(task: Task, userId: String) {
        val effectiveUserId = userId.ifBlank { "default_user" }
        dbHelper.updateTask(task)
        refreshTasks(effectiveUserId)
        com.example.taskflow.ui.TaskFlowWidgetProvider.updateAllWidgets(appContext)
    }

    fun deleteTask(taskId: Int, userId: String) {
        val effectiveUserId = userId.ifBlank { "default_user" }
        dbHelper.deleteTask(taskId)
        refreshTasks(effectiveUserId)
        com.example.taskflow.ui.TaskFlowWidgetProvider.updateAllWidgets(appContext)
    }

    fun getTaskById(taskId: Int): Task? {
        return dbHelper.getTaskById(taskId)
    }

    fun getChecklist(taskId: Int) = dbHelper.getChecklistForTask(taskId)

    fun saveChecklist(taskId: Int, items: List<ChecklistItem>) {
        dbHelper.replaceChecklistForTask(taskId, items)
    }
}
