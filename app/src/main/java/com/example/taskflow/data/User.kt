package com.example.taskflow.data

data class User(
    val email: String,
    val name: String,
    val password: String = "",
    val avatarIndex: Int = 0,
    val role: String = "user",
    val totalPoints: Int = 0,
    val isLocked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
