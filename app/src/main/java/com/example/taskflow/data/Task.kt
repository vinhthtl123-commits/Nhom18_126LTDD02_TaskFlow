package com.example.taskflow.data

data class Task(
    var id: Int = 0,
    var userId: String = "default_user",
    var title: String,
    var description: String = "",
    var date: Long = System.currentTimeMillis(),
    var createdAt: Long = System.currentTimeMillis(),
    var time: String = "08:00",
    var category: String = "Học tập",
    var priority: String = "Cao", // "Cao", "Trung bình", "Thấp"
    var status: String = "Chưa hoàn thành", // "Đang làm", "Chưa hoàn thành", "Hoàn thành"
    var isCompleted: Boolean = false,
    var isPinned: Boolean = false,
    var hasReminder: Boolean = true,
    var reminderMinutes: Int = 15,
    var locationName: String = "",
    var locationAddress: String = "",
    var locationRadius: Int = 300,
    var notifyOnLeave: Boolean = false,
    var note: String = ""
)
