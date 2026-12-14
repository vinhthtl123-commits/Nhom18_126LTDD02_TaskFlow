package com.example.taskflow.ui

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.taskflow.R
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.databinding.ActivityRewardShopBinding

class RewardShopActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRewardShopBinding
    private lateinit var dbHelper: TaskDatabaseHelper
    private lateinit var prefs: SharedPrefsManager

    private data class PersonaItem(
        val key: String,
        val title: String,
        val desc: String,
        val cost: Int
    )

    private val personas = listOf(
        PersonaItem(SharedPrefsManager.PERSONA_GANGSTER, "😈 Giang hồ có tâm", "Khịa lười biếng hài hước, xưng tui - ông/bà, thúc đẩy làm việc.", 0),
        PersonaItem(SharedPrefsManager.PERSONA_STRICT_MOM, "👩 Mẹ khó tính", "Nhắc nhở sát sao kiểu mẹ hiền hay cằn nhằn, lo cho tương lai.", 100),
        PersonaItem(SharedPrefsManager.PERSONA_PRESSURE_BOSS, "💼 Sếp tổng áp lực", "Ngắn gọn, dứt khoát, dí deadline và KPI liên tục.", 150),
        PersonaItem(SharedPrefsManager.PERSONA_SWEET_PARTNER, "💖 Người yêu dịu dàng", "Ngọt ngào, âu yếm, nhắc làm việc nhẹ nhàng kẻo mệt.", 200)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRewardShopBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = TaskDatabaseHelper(this)
        prefs = SharedPrefsManager(this)

        binding.btnBackShop.setOnClickListener { finish() }
        renderShop()
    }

    private fun renderShop() {
        val email = prefs.getEffectiveUserId()
        val effectiveEmail = if (email == "default_user") "vu@taskflow.com" else email
        val points = dbHelper.getUserTotalPoints(effectiveEmail)
        val unlocked = prefs.getUnlockedPersonas()
        val active = prefs.getSelectedAiPersona()

        binding.tvShopPointsBalance.text = "Điểm hiện có: $points đ"
        val activeName = personas.find { it.key == active }?.title ?: "Giang hồ có tâm"
        binding.tvShopActivePersona.text = "Đang kích hoạt: $activeName"

        binding.shopPersonaList.removeAllViews()
        for (item in personas) {
            val isUnlocked = unlocked.contains(item.key) || item.cost == 0
            val isActive = active == item.key

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_card_rounded)
                setPadding(30, 26, 30, 26)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 18 }
            }

            val tvTitle = TextView(this).apply {
                text = if (item.cost == 0) "${item.title} (Miễn phí)" else "${item.title} — ${item.cost} đ"
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            }

            val tvDesc = TextView(this).apply {
                text = item.desc
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                setPadding(0, 8, 0, 14)
            }

            val btn = Button(this).apply {
                text = when {
                    isActive -> "✅ Đang sử dụng"
                    isUnlocked -> "Kích hoạt ngay"
                    points >= item.cost -> "Mở khóa (-${item.cost} đ)"
                    else -> "Thiếu ${item.cost - points} đ"
                }
                isEnabled = !isActive && (isUnlocked || points >= item.cost)
                setTextColor(Color.WHITE)
                setBackgroundColor(
                    when {
                        isActive -> Color.parseColor("#059669")
                        isUnlocked -> Color.parseColor("#4F46E5")
                        points >= item.cost -> Color.parseColor("#D97706")
                        else -> Color.parseColor("#94A3B8")
                    }
                )
                setOnClickListener {
                    if (isUnlocked) {
                        prefs.setSelectedAiPersona(item.key)
                        Toast.makeText(this@RewardShopActivity, "Đã chuyển sang ${item.title}!", Toast.LENGTH_SHORT).show()
                        renderShop()
                    } else {
                        AlertDialog.Builder(this@RewardShopActivity)
                            .setTitle("Mở khóa tính cách AI")
                            .setMessage("Dùng ${item.cost} điểm để mở khóa \"${item.title}\"?")
                            .setPositiveButton("Đổi ngay") { _, _ ->
                                val ok = dbHelper.addPointTransaction(
                                    effectiveEmail,
                                    -item.cost,
                                    "redeem",
                                    "Mở khóa tính cách AI: ${item.title}"
                                )
                                if (ok) {
                                    prefs.unlockPersona(item.key)
                                    prefs.setSelectedAiPersona(item.key)
                                    Toast.makeText(this@RewardShopActivity, "🎉 Đã mở khóa & kích hoạt ${item.title}!", Toast.LENGTH_LONG).show()
                                    renderShop()
                                }
                            }
                            .setNegativeButton("Hủy", null)
                            .show()
                    }
                }
            }

            card.addView(tvTitle)
            card.addView(tvDesc)
            card.addView(btn)
            binding.shopPersonaList.addView(card)
        }
    }
}
