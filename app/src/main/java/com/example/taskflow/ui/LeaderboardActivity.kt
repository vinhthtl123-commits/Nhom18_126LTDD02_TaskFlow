package com.example.taskflow.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.taskflow.R
import com.example.taskflow.data.AvatarHelper
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper

class LeaderboardActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = TaskDatabaseHelper(this)
        val prefs = SharedPrefsManager(this)
        val myEmail = prefs.getEffectiveUserId()
        val leaderboard = db.getMonthlyLeaderboard()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ContextCompat.getColor(this@LeaderboardActivity, R.color.bg_screen))
            fitsSystemWindows = true
            setPadding(32, 32, 32, 32)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 24)
        }
        val btnBack = ImageView(this).apply {
            setImageResource(R.drawable.ic_arrow_back)
            setPadding(12, 12, 12, 12)
            setOnClickListener { finish() }
        }
        val tvTitle = TextView(this).apply {
            text = "🏆 Bảng xếp hạng Nhóm"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 16
            }
        }
        val btnGifts = TextView(this).apply {
            text = "🎁 Quà"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.primary))
            setOnClickListener {
                startActivity(Intent(this@LeaderboardActivity, LeaderboardGiftsActivity::class.java))
            }
        }
        header.addView(btnBack)
        header.addView(tvTitle)
        header.addView(btnGifts)
        root.addView(header)

        val listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (entry in leaderboard) {
            val isMe = entry.userEmail.equals(myEmail, ignoreCase = true)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_card_rounded)
                setPadding(28, 24, 28, 24)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 16 }
            }
            val tvRank = TextView(this).apply {
                text = when (entry.rank) {
                    1 -> "🥇"
                    2 -> "🥈"
                    3 -> "🥉"
                    else -> "#${entry.rank}"
                }
                textSize = if (entry.rank <= 3) 20f else 15f
                setTypeface(null, Typeface.BOLD)
                width = 90
            }
            val iv = ImageView(this).apply {
                setImageResource(AvatarHelper.getAvatarRes(entry.avatarIndex))
                layoutParams = LinearLayout.LayoutParams(88, 88).apply { marginEnd = 20 }
            }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvName = TextView(this).apply {
                text = if (isMe) "${entry.userName} (Bạn)" else entry.userName
                textSize = 15.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(
                    if (isMe) ContextCompat.getColor(context, R.color.primary)
                    else ContextCompat.getColor(context, R.color.text_primary)
                )
            }
            val tvSub = TextView(this).apply {
                text = "${entry.userEmail} · Tổng: ${entry.totalPoints} đ"
                textSize = 12f
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            }
            col.addView(tvName)
            col.addView(tvSub)
            val tvPts = TextView(this).apply {
                text = "${entry.monthlyPoints} đ"
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#D97706"))
            }
            card.addView(tvRank)
            card.addView(iv)
            card.addView(col)
            card.addView(tvPts)
            listContainer.addView(card)
        }
        root.addView(listContainer)

        val btnShop = Button(this).apply {
            text = "🛍️ Cửa hàng đổi Tính cách AI"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#4F46E5"))
            setOnClickListener {
                startActivity(Intent(this@LeaderboardActivity, RewardShopActivity::class.java))
            }
        }
        root.addView(btnShop)
        setContentView(root)
    }
}
