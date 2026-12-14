package com.example.taskflow.data

data class ChecklistItem(
    var id: Int = 0,
    var taskId: Int = 0,
    var title: String,
    var isCompleted: Boolean = false
)
