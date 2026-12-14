package com.example.taskflow.data

data class Gift(
    val id: Int = 0,
    val name: String,
    val description: String = "",
    val pointsRequired: Int,
    val stock: Int = 10,
    val category: String = "In logo TaskFlow",
    val createdAt: Long = System.currentTimeMillis()
)

data class PointTransaction(
    val id: Int = 0,
    val userEmail: String,
    val points: Int,
    val source: String, // "focus", "random_event", "task", "admin_bonus", "redeem"
    val description: String,
    val monthYear: String, // e.g. "2026-12"
    val createdAt: Long = System.currentTimeMillis()
)

data class LeaderboardEntry(
    val rank: Int,
    val userEmail: String,
    val userName: String,
    val avatarIndex: Int,
    val monthlyPoints: Int,
    val totalPoints: Int
)

data class GiftRedemption(
    val id: Int = 0,
    val userEmail: String,
    val userName: String = "",
    val giftId: Int,
    val giftName: String,
    val pointsSpent: Int,
    val monthYear: String,
    val status: String = "pending", // "pending", "delivered"
    val createdAt: Long = System.currentTimeMillis()
)
