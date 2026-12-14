package com.example.taskflow.ui

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.taskflow.R
import com.example.taskflow.data.AvatarHelper
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.databinding.ActivityLeaderboardGiftsBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class LeaderboardGiftsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLeaderboardGiftsBinding
    private lateinit var dbHelper: TaskDatabaseHelper
    private lateinit var prefsManager: SharedPrefsManager
    private var currentTab = 0 // 0 = Leaderboard, 1 = Gifts
    private val selectedCal = Calendar.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLeaderboardGiftsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = TaskDatabaseHelper(this)
        prefsManager = SharedPrefsManager(this)

        currentTab = intent.getIntExtra("INITIAL_TAB", 0)

        binding.btnBackLeaderboard.setOnClickListener { finish() }

        binding.tabLeaderboard.setOnClickListener {
            currentTab = 0
            updateTabsUi()
            renderContent()
        }

        binding.tabGifts.setOnClickListener {
            currentTab = 1
            updateTabsUi()
            renderContent()
        }

        binding.btnPrevMonth.setOnClickListener {
            selectedCal.add(Calendar.MONTH, -1)
            renderContent()
        }

        binding.btnNextMonth.setOnClickListener {
            selectedCal.add(Calendar.MONTH, 1)
            renderContent()
        }

        binding.btnMyRedemptions.setOnClickListener {
            showMyRedemptionsDialog()
        }

        updateTabsUi()
        renderContent()
    }

    private fun selectedMonthYear(): String {
        return String.format(Locale.US, "%04d-%02d", selectedCal.get(Calendar.YEAR), selectedCal.get(Calendar.MONTH) + 1)
    }

    private fun updateTabsUi() {
        if (currentTab == 0) {
            binding.tabLeaderboard.setBackgroundResource(R.drawable.bg_hero_progress)
            binding.tabLeaderboard.setTextColor(Color.WHITE)
            binding.tabGifts.background = null
            binding.tabGifts.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            binding.monthSelectorBar.visibility = View.VISIBLE
        } else {
            binding.tabGifts.setBackgroundResource(R.drawable.bg_hero_progress)
            binding.tabGifts.setTextColor(Color.WHITE)
            binding.tabLeaderboard.background = null
            binding.tabLeaderboard.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            binding.monthSelectorBar.visibility = View.GONE
        }
    }

    private fun renderContent() {
        val monthYear = selectedMonthYear()
        binding.tvSelectedMonth.text = "Tháng ${selectedCal.get(Calendar.MONTH) + 1}/${selectedCal.get(Calendar.YEAR)}"

        val email = prefsManager.getLoggedInUserEmail().ifBlank { "vu@taskflow.com" }
        val myMonthlyPts = dbHelper.getUserMonthlyPoints(email, monthYear)
        val myTotalPts = dbHelper.getUserTotalPoints(email)
        val leaderboard = dbHelper.getMonthlyLeaderboard(monthYear)
        val myRank = leaderboard.find { it.userEmail.equals(email, ignoreCase = true) }?.rank

        binding.tvMyMonthlyPoints.text = "Điểm tháng ${selectedCal.get(Calendar.MONTH) + 1}: $myMonthlyPts đ"
        binding.tvMyTotalPoints.text = "Điểm khả dụng đổi quà: $myTotalPts đ"
        binding.tvMyRankBadge.text = if (myRank != null) "Hạng #$myRank" else "Hạng #-"

        binding.containerList.removeAllViews()
        if (currentTab == 0) {
            renderLeaderboard(leaderboard, email)
        } else {
            renderGifts(email, myTotalPts)
        }
    }

    private fun renderLeaderboard(entries: List<com.example.taskflow.data.LeaderboardEntry>, myEmail: String) {
        if (entries.isEmpty()) {
            val tv = TextView(this).apply {
                text = "Chưa có dữ liệu xếp hạng trong tháng này."
                setPadding(16, 32, 16, 16)
                gravity = Gravity.CENTER
            }
            binding.containerList.addView(tv)
            return
        }

        for (entry in entries) {
            val isMe = entry.userEmail.equals(myEmail, ignoreCase = true)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_card_rounded)
                setPadding(28, 24, 28, 24)
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.bottomMargin = 18
                layoutParams = lp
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
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                width = 92
            }

            val ivAvatar = ImageView(this).apply {
                setImageResource(AvatarHelper.getAvatarRes(entry.avatarIndex))
                layoutParams = LinearLayout.LayoutParams(92, 92).apply {
                    marginEnd = 22
                }
            }

            val infoCol = LinearLayout(this).apply {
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
                text = entry.userEmail
                textSize = 12f
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            }

            infoCol.addView(tvName)
            infoCol.addView(tvSub)

            val tvPts = TextView(this).apply {
                text = "${entry.monthlyPoints} đ"
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#D97706"))
            }

            card.addView(tvRank)
            card.addView(ivAvatar)
            card.addView(infoCol)
            card.addView(tvPts)
            binding.containerList.addView(card)
        }
    }

    private fun renderGifts(email: String, myTotalPts: Int) {
        val gifts = dbHelper.getAllGifts()
        if (gifts.isEmpty()) {
            val tv = TextView(this).apply {
                text = "Hiện chưa có quà tặng nào."
                setPadding(16, 32, 16, 16)
                gravity = Gravity.CENTER
            }
            binding.containerList.addView(tv)
            return
        }

        for (gift in gifts) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_card_rounded)
                setPadding(30, 26, 30, 26)
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.bottomMargin = 20
                layoutParams = lp
            }

            val topRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val tvTitle = TextView(this).apply {
                text = "🎁 ${gift.name}"
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val tvCost = TextView(this).apply {
                text = "${gift.pointsRequired} điểm"
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#4F46E5"))
            }

            topRow.addView(tvTitle)
            topRow.addView(tvCost)

            val tvDesc = TextView(this).apply {
                text = "${gift.description}\nCòn lại: ${gift.stock} phần · ${gift.category}"
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                setPadding(0, 10, 0, 14)
            }

            val btnRedeem = Button(this).apply {
                val canRedeem = gift.stock > 0 && myTotalPts >= gift.pointsRequired
                text = when {
                    gift.stock <= 0 -> "Đã hết hàng"
                    myTotalPts < gift.pointsRequired -> "Thiếu ${gift.pointsRequired - myTotalPts} điểm"
                    else -> "Đổi quà ngay (-${gift.pointsRequired} đ)"
                }
                isEnabled = canRedeem
                setTextColor(Color.WHITE)
                setBackgroundColor(
                    if (canRedeem) Color.parseColor("#4F46E5") else Color.parseColor("#94A3B8")
                )
                setOnClickListener {
                    AlertDialog.Builder(this@LeaderboardGiftsActivity)
                        .setTitle("Xác nhận đổi quà")
                        .setMessage("Bạn muốn dùng ${gift.pointsRequired} điểm để đổi \"${gift.name}\"?")
                        .setPositiveButton("Đổi ngay") { _, _ ->
                            val (ok, msg) = dbHelper.redeemGift(email, gift.id)
                            Toast.makeText(this@LeaderboardGiftsActivity, msg, Toast.LENGTH_LONG).show()
                            if (ok) renderContent()
                        }
                        .setNegativeButton("Hủy", null)
                        .show()
                }
            }

            card.addView(topRow)
            card.addView(tvDesc)
            card.addView(btnRedeem)
            binding.containerList.addView(card)
        }
    }

    private fun showMyRedemptionsDialog() {
        val email = prefsManager.getLoggedInUserEmail().ifBlank { "vu@taskflow.com" }
        val list = dbHelper.getAllRedemptions(email)
        val df = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val message = if (list.isEmpty()) {
            "Bạn chưa đổi hoặc nhận phần quà nào."
        } else {
            list.joinToString("\n\n") {
                val statusLabel = if (it.status == "delivered") "✅ Đã trao" else "⏳ Chờ Admin trao"
                "🎁 ${it.giftName}\n   Tháng ${it.monthYear} · ${it.pointsSpent}đ · $statusLabel\n   ${df.format(Date(it.createdAt))}"
            }
        }
        AlertDialog.Builder(this)
            .setTitle("Lịch sử quà tặng của bạn")
            .setMessage(message)
            .setPositiveButton("Đóng", null)
            .show()
    }
}
