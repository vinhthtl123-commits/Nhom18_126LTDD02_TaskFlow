package com.example.taskflow.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.taskflow.data.ChecklistItem
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.Task
import com.example.taskflow.data.TaskRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class TaskViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TaskRepository.getInstance(application)
    private val prefsManager = SharedPrefsManager(application)

    val tasks: StateFlow<List<Task>> = repository.tasksFlow

    init {
        loadTasks()
    }

    fun getCurrentUserId(): String {
        return prefsManager.getLoggedInUserEmail().ifBlank { "default_user" }
    }

    fun loadTasks() {
        viewModelScope.launch {
            repository.refreshTasks(getCurrentUserId())
        }
    }

    fun addTask(task: Task) {
        viewModelScope.launch {
            repository.addTask(task, getCurrentUserId())
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            repository.updateTask(task, getCurrentUserId())
        }
    }

    fun deleteTask(taskId: Int) {
        viewModelScope.launch {
            repository.deleteTask(taskId, getCurrentUserId())
        }
    }

    fun toggleTaskComplete(task: Task, isChecked: Boolean) {
        task.isCompleted = isChecked
        task.status = if (isChecked) "Hoàn thành" else "Chưa hoàn thành"
        updateTask(task)
    }

    fun toggleTaskComplete(task: Task) {
        toggleTaskComplete(task, !task.isCompleted)
    }

    fun getChecklist(taskId: Int) = repository.getChecklist(taskId)

    fun saveChecklist(taskId: Int, items: List<ChecklistItem>) {
        repository.saveChecklist(taskId, items)
        loadTasks()
    }
}
