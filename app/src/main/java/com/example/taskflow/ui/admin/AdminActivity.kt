/**
 * Màn hình Quản trị viên TaskFlow: quản lý tài khoản người dùng, điểm thưởng tháng và danh mục quà tặng.
 */
package com.example.taskflow.ui.admin

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.taskflow.R
import com.example.taskflow.data.Gift
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.data.User
import com.example.taskflow.databinding.ActivityAdminBinding
import com.example.taskflow.ui.auth.LoginActivity
import java.util.Calendar
import java.util.Locale

class AdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminBinding
    private lateinit var dbHelper: TaskDatabaseHelper
    private lateinit var prefsManager: SharedPrefsManager
    private var currentTab = 0 // 0: Users, 1: Monthly Leaderboard, 2: Gifts
    private val selectedCal = Calendar.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = TaskDatabaseHelper(this)
        prefsManager = SharedPrefsManager(this)

        binding.btnAdminLogout.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Đăng xuất Admin")
                .setMessage("Bạn muốn đăng xuất khỏi trang quản trị?")
                .setPositiveButton("Đăng xuất") { _, _ ->
                    prefsManager.clearSession()
                    val intent = Intent(this, LoginActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                }
                .setNegativeButton("Hủy", null)
                .show()
        }

        binding.tabAdminUsers.setOnClickListener { switchTab(0) }
        binding.tabAdminLeaderboard.setOnClickListener { switchTab(1) }
        binding.tabAdminGifts.setOnClickListener { switchTab(2) }

        binding.etAdminSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderContent()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnAdminPrimaryAction.setOnClickListener {
            when (currentTab) {
                0 -> showAddUserDialog()
                2 -> showGiftFormDialog(null)
            }
        }

        binding.btnAdminPrevMonth.setOnClickListener {
            selectedCal.add(Calendar.MONTH, -1)
            renderContent()
        }
        binding.btnAdminNextMonth.setOnClickListener {
            selectedCal.add(Calendar.MONTH, 1)
            renderContent()
        }

        switchTab(0)
    }

    private fun selectedMonthYear(): String {
        return String.format(Locale.US, "%04d-%02d", selectedCal.get(Calendar.YEAR), selectedCal.get(Calendar.MONTH) + 1)
    }

    private fun switchTab(tab: Int) {
        currentTab = tab
        val tabs = listOf(binding.tabAdminUsers, binding.tabAdminLeaderboard, binding.tabAdminGifts)
        tabs.forEachIndexed { index, tv ->
            if (index == tab) {
                tv.setBackgroundResource(R.drawable.bg_hero_progress)
                tv.setTextColor(Color.WHITE)
            } else {
                tv.background = null
                tv.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            }
        }

        when (tab) {
            0 -> {
                binding.adminActionBar.visibility = View.VISIBLE
                binding.etAdminSearch.visibility = View.VISIBLE
                binding.btnAdminPrimaryAction.visibility = View.VISIBLE
                binding.btnAdminPrimaryAction.text = "+ Thêm user"
                binding.adminMonthBar.visibility = View.GONE
            }
            1 -> {
                binding.adminActionBar.visibility = View.GONE
                binding.adminMonthBar.visibility = View.VISIBLE
            }
            2 -> {
                binding.adminActionBar.visibility = View.VISIBLE
                binding.etAdminSearch.visibility = View.GONE
                binding.btnAdminPrimaryAction.visibility = View.VISIBLE
                binding.btnAdminPrimaryAction.text = "+ Thêm quà tặng"
                binding.adminMonthBar.visibility = View.GONE
            }
        }
        renderContent()
    }

    private fun renderContent() {
        binding.adminContainerList.removeAllViews()
        when (currentTab) {
            0 -> renderUsersTab()
            1 -> renderLeaderboardTab()
            2 -> renderGiftsTab()
        }
    }

    // ==================== TAB 1: USERS ====================

    private fun renderUsersTab() {
        val query = binding.etAdminSearch.text.toString().trim().lowercase()
        val users = dbHelper.getAllUsers().filter {
            query.isEmpty() || it.name.lowercase().contains(query) || it.email.lowercase().contains(query)
        }
        val month = selectedMonthYear()

        for (user in users) {
            val monthlyPts = dbHelper.getUserMonthlyPoints(user.email, month)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_card_rounded)
                setPadding(26, 22, 26, 22)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 16 }
            }

            val roleBadge = if (user.role == "admin") " [ADMIN]" else ""
            val lockBadge = if (user.isLocked) " 🔒 Đã khóa" else " ✅ Hoạt động"

            val tvName = TextView(this).apply {
                text = "${user.name}$roleBadge"
                textSize = 15.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            }

            val tvInfo = TextView(this).apply {
                text = "${user.email} ·$lockBadge\nTháng này: $monthlyPts đ · Khả dụng: ${user.totalPoints} đ"
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                setPadding(0, 6, 0, 12)
            }

            card.addView(tvName)
            card.addView(tvInfo)

            if (user.role != "admin") {
                val btnRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                }

                val btnEdit = smallActionButton("Sửa / Điểm", "#4F46E5") {
                    showEditUserAndPointsDialog(user)
                }
                val btnLock = smallActionButton(
                    if (user.isLocked) "Mở khóa" else "Khóa",
                    if (user.isLocked) "#059669" else "#D97706"
                ) {
                    dbHelper.updateUserAdmin(user.email, user.name, user.role, !user.isLocked)
                    Toast.makeText(this, if (user.isLocked) "Đã mở khóa ${user.name}" else "Đã khóa ${user.name}", Toast.LENGTH_SHORT).show()
                    renderContent()
                }
                val btnDelete = smallActionButton("Xóa", "#DC2626") {
                    AlertDialog.Builder(this)
                        .setTitle("Xóa tài khoản")
                        .setMessage("Xóa tài khoản ${user.email}?")
                        .setPositiveButton("Xóa") { _, _ ->
                            dbHelper.deleteUser(user.email)
                            renderContent()
                        }
                        .setNegativeButton("Hủy", null)
                        .show()
                }

                btnRow.addView(btnEdit)
                btnRow.addView(btnLock)
                btnRow.addView(btnDelete)
                card.addView(btnRow)
            }

            binding.adminContainerList.addView(card)
        }
    }

    private fun showAddUserDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val etName = EditText(this).apply { hint = "Họ và tên" }
        val etEmail = EditText(this).apply { hint = "Email" }
        val etPass = EditText(this).apply { hint = "Mật khẩu"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        layout.addView(etName)
        layout.addView(etEmail)
        layout.addView(etPass)

        AlertDialog.Builder(this)
            .setTitle("Thêm tài khoản người dùng")
            .setView(layout)
            .setPositiveButton("Tạo") { _, _ ->
                val name = etName.text.toString().trim()
                val email = etEmail.text.toString().trim().lowercase()
                val pass = etPass.text.toString().trim()
                if (name.isEmpty() || email.isEmpty() || pass.isEmpty()) {
                    Toast.makeText(this, "Vui lòng nhập đủ thông tin!", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val ok = dbHelper.registerUser(User(email = email, name = name, password = pass, avatarIndex = 1))
                Toast.makeText(this, if (ok) "Đã tạo tài khoản $email" else "Email đã tồn tại!", Toast.LENGTH_SHORT).show()
                renderContent()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun showEditUserAndPointsDialog(user: User) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val etName = EditText(this).apply { setText(user.name); hint = "Họ và tên" }
        val etBonus = EditText(this).apply {
            hint = "Cộng/trừ điểm (vd: 50 hoặc -20)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
        }
        val etReason = EditText(this).apply { hint = "Lý do điều chỉnh điểm" }
        layout.addView(etName)
        layout.addView(etBonus)
        layout.addView(etReason)

        AlertDialog.Builder(this)
            .setTitle("Cập nhật: ${user.email}")
            .setView(layout)
            .setPositiveButton("Lưu") { _, _ ->
                val newName = etName.text.toString().trim().ifEmpty { user.name }
                dbHelper.updateUserAdmin(user.email, newName, user.role, user.isLocked)
                val delta = etBonus.text.toString().trim().toIntOrNull() ?: 0
                if (delta != 0) {
                    val reason = etReason.text.toString().trim().ifEmpty { "Admin điều chỉnh điểm" }
                    dbHelper.addPointTransaction(user.email, delta, "admin_bonus", reason, selectedMonthYear())
                }
                Toast.makeText(this, "Đã cập nhật thông tin!", Toast.LENGTH_SHORT).show()
                renderContent()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    // ==================== TAB 2: MONTHLY LEADERBOARD ====================

    private fun renderLeaderboardTab() {
        val month = selectedMonthYear()
        binding.tvAdminMonth.text = "Tháng ${selectedCal.get(Calendar.MONTH) + 1}/${selectedCal.get(Calendar.YEAR)}"

        val entries = dbHelper.getMonthlyLeaderboard(month)
        for (entry in entries) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_card_rounded)
                setPadding(26, 22, 26, 22)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 16 }
            }

            val medal = when (entry.rank) {
                1 -> "🥇"
                2 -> "🥈"
                3 -> "🥉"
                else -> "#${entry.rank}"
            }

            val tvHeader = TextView(this).apply {
                text = "$medal ${entry.userName} — ${entry.monthlyPoints} điểm"
                textSize = 15.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            }

            val tvEmail = TextView(this).apply {
                text = "${entry.userEmail} · Tổng khả dụng: ${entry.totalPoints} đ"
                textSize = 12.5f
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                setPadding(0, 4, 0, 12)
            }

            val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val btnBonus = smallActionButton("+ Thưởng điểm", "#4F46E5") {
                showAwardPointsDialog(entry.userEmail, entry.userName, month)
            }
            val btnAwardGift = smallActionButton("🎁 Trao quà tháng", "#059669") {
                showAwardGiftDialog(entry.userEmail, entry.userName, month)
            }
            btnRow.addView(btnBonus)
            btnRow.addView(btnAwardGift)

            card.addView(tvHeader)
            card.addView(tvEmail)
            card.addView(btnRow)
            binding.adminContainerList.addView(card)
        }
    }

    private fun showAwardPointsDialog(email: String, name: String, month: String) {
        val etPts = EditText(this).apply {
            hint = "Số điểm thưởng (vd: 50)"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val box = LinearLayout(this).apply {
            setPadding(40, 20, 40, 10)
            addView(etPts)
        }
        AlertDialog.Builder(this)
            .setTitle("Thưởng điểm tháng $month cho $name")
            .setView(box)
            .setPositiveButton("Thưởng") { _, _ ->
                val pts = etPts.text.toString().trim().toIntOrNull() ?: 0
                if (pts > 0) {
                    dbHelper.addPointTransaction(email, pts, "admin_bonus", "Admin thưởng điểm BXH tháng $month", month)
                    Toast.makeText(this, "Đã cộng +$pts điểm cho $name", Toast.LENGTH_SHORT).show()
                    renderContent()
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun showAwardGiftDialog(email: String, name: String, month: String) {
        val gifts = dbHelper.getAllGifts().filter { it.stock > 0 }
        if (gifts.isEmpty()) {
            Toast.makeText(this, "Không còn quà tặng nào trong kho!", Toast.LENGTH_SHORT).show()
            return
        }
        val titles = gifts.map { "${it.name} (Còn: ${it.stock})" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Chọn quà trao cho $name (Tháng $month)")
            .setItems(titles) { _, which ->
                val (_, msg) = dbHelper.awardMonthlyGiftToUser(email, gifts[which].id, month)
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                renderContent()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    // ==================== TAB 3: GIFTS MANAGEMENT ====================

    private fun renderGiftsTab() {
        val btnHistory = Button(this).apply {
            text = "📋 Xem & duyệt lịch sử đổi/trao quà"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#0F766E"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 18 }
            setOnClickListener { showRedemptionsHistoryDialog() }
        }
        binding.adminContainerList.addView(btnHistory)

        val gifts = dbHelper.getAllGifts()
        for (gift in gifts) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_card_rounded)
                setPadding(26, 22, 26, 22)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 16 }
            }

            val tvName = TextView(this).apply {
                text = "🎁 ${gift.name}"
                textSize = 15.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            }

            val tvMeta = TextView(this).apply {
                text = "${gift.description}\nĐiểm đổi: ${gift.pointsRequired} đ · Tồn kho: ${gift.stock} · ${gift.category}"
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                setPadding(0, 6, 0, 12)
            }

            val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val btnEdit = smallActionButton("Sửa", "#4F46E5") { showGiftFormDialog(gift) }
            val btnDelete = smallActionButton("Xóa", "#DC2626") {
                AlertDialog.Builder(this)
                    .setTitle("Xóa loại quà tặng")
                    .setMessage("Xóa \"${gift.name}\" khỏi danh sách?")
                    .setPositiveButton("Xóa") { _, _ ->
                        dbHelper.deleteGift(gift.id)
                        renderContent()
                    }
                    .setNegativeButton("Hủy", null)
                    .show()
            }
            btnRow.addView(btnEdit)
            btnRow.addView(btnDelete)

            card.addView(tvName)
            card.addView(tvMeta)
            card.addView(btnRow)
            binding.adminContainerList.addView(card)
        }
    }

    private fun showGiftFormDialog(existing: Gift?) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val etName = EditText(this).apply { hint = "Tên quà (vd: Vở Note TaskFlow)"; setText(existing?.name ?: "") }
        val etDesc = EditText(this).apply { hint = "Mô tả (in logo TaskFlow...)"; setText(existing?.description ?: "") }
        val etPoints = EditText(this).apply {
            hint = "Số điểm cần để đổi"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(existing?.pointsRequired?.toString() ?: "")
        }
        val etStock = EditText(this).apply {
            hint = "Số lượng tồn kho"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(existing?.stock?.toString() ?: "20")
        }
        val etCat = EditText(this).apply {
            hint = "Loại (vd: In logo TaskFlow)"
            setText(existing?.category ?: "In logo TaskFlow")
        }
        layout.addView(etName)
        layout.addView(etDesc)
        layout.addView(etPoints)
        layout.addView(etStock)
        layout.addView(etCat)

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Thêm loại quà tặng mới" else "Sửa quà tặng")
            .setView(layout)
            .setPositiveButton("Lưu") { _, _ ->
                val name = etName.text.toString().trim()
                val pts = etPoints.text.toString().trim().toIntOrNull() ?: 100
                val stock = etStock.text.toString().trim().toIntOrNull() ?: 10
                if (name.isEmpty()) {
                    Toast.makeText(this, "Vui lòng nhập tên quà tặng!", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val gift = Gift(
                    id = existing?.id ?: 0,
                    name = name,
                    description = etDesc.text.toString().trim(),
                    pointsRequired = pts,
                    stock = stock,
                    category = etCat.text.toString().trim().ifEmpty { "In logo TaskFlow" }
                )
                if (existing == null) dbHelper.insertGift(gift) else dbHelper.updateGift(gift)
                Toast.makeText(this, "Đã lưu quà tặng!", Toast.LENGTH_SHORT).show()
                renderContent()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun showRedemptionsHistoryDialog() {
        val list = dbHelper.getAllRedemptions()
        if (list.isEmpty()) {
            Toast.makeText(this, "Chưa có lượt đổi/trao quà nào.", Toast.LENGTH_SHORT).show()
            return
        }
        val items = list.map {
            val st = if (it.status == "delivered") "✅ Đã giao" else "⏳ Chờ giao (Bấm để xác nhận)"
            "${it.userName} - ${it.giftName} (${it.monthYear})\n$st"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Lịch sử đổi & trao quà")
            .setItems(items) { _, which ->
                val item = list[which]
                if (item.status != "delivered") {
                    dbHelper.markRedemptionDelivered(item.id)
                    Toast.makeText(this, "Đã xác nhận giao ${item.giftName} cho ${item.userName}!", Toast.LENGTH_SHORT).show()
                }
            }
            .setPositiveButton("Đóng", null)
            .show()
    }

    private fun smallActionButton(label: String, colorHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor(colorHex))
            gravity = Gravity.CENTER
            setPadding(24, 14, 24, 14)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = 12 }
            setOnClickListener { onClick() }
        }
    }
}
