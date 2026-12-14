package com.example.taskflow.ui

import android.Manifest
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import coil.load
import coil.transform.CircleCropTransformation
import com.example.taskflow.ProfileSetupActivity
import com.example.taskflow.R
import com.example.taskflow.data.AvatarHelper
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.databinding.FragmentSettingsBinding
import com.example.taskflow.ui.auth.LoginActivity

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private lateinit var prefs: SharedPrefsManager

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                continueTestEventAlertAfterNotificationPerm()
            } else {
                Toast.makeText(
                    requireContext(),
                    "Cần cấp quyền Thông báo để hiển thị cảnh báo sự kiện!",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = SharedPrefsManager(requireContext())

        updateThemeSelectionUi(prefs.getThemeMode())
        binding.switchSettingsReminder.isChecked = prefs.isReminderEnabled()
        binding.tvReminderMinutesLabel.text = "${prefs.getReminderMinutes()} phút trước"

        binding.switchAiRoastMode.isChecked = prefs.isAiRoastMode()
        binding.switchAiRoastMode.setOnCheckedChangeListener { _, checked ->
            prefs.setAiRoastMode(checked)
            Toast.makeText(
                requireContext(),
                if (checked) "😈 Đã bật AI Cục súc (Giang hồ có tâm)" else "😇 Đã chuyển sang AI Lịch sự",
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.switchAiTts.isChecked = prefs.isAiTtsEnabled()
        binding.switchAiTts.setOnCheckedChangeListener { _, checked ->
            prefs.setAiTtsEnabled(checked)
            Toast.makeText(
                requireContext(),
                if (checked) "🔊 Đã bật AI đọc giọng nói" else "🔇 Đã tắt AI đọc giọng nói",
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.switchShakeToAdd.isChecked = prefs.isShakeToAddEnabled()
        binding.switchShakeToAdd.setOnCheckedChangeListener { _, checked ->
            prefs.setShakeToAddEnabled(checked)
            Toast.makeText(
                requireContext(),
                if (checked) "📳 Đã bật lắc máy thêm việc nhanh" else "Đã tắt lắc máy thêm việc nhanh",
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.optThemeLight.setOnClickListener {
            prefs.saveThemeMode(SharedPrefsManager.THEME_LIGHT)
            updateThemeSelectionUi(SharedPrefsManager.THEME_LIGHT)
        }
        binding.optThemeDark.setOnClickListener {
            prefs.saveThemeMode(SharedPrefsManager.THEME_DARK)
            updateThemeSelectionUi(SharedPrefsManager.THEME_DARK)
        }

        binding.btnEditProfile.setOnClickListener {
            startActivity(Intent(requireContext(), ProfileSetupActivity::class.java))
        }
        binding.cardUserProfile.setOnClickListener {
            startActivity(Intent(requireContext(), ProfileSetupActivity::class.java))
        }

        binding.switchSettingsReminder.setOnCheckedChangeListener { _, checked ->
            prefs.setReminderEnabled(checked)
        }

        binding.rowReminderBefore.setOnClickListener {
            val options = arrayOf(
                "5 phút trước",
                "15 phút trước",
                "30 phút trước",
                "📍 Mở Nhắc theo địa điểm"
            )
            AlertDialog.Builder(requireContext())
                .setTitle("Tùy chọn nhắc nhở")
                .setItems(options) { _, which ->
                    when (which) {
                        0 -> { prefs.setReminderMinutes(5); binding.tvReminderMinutesLabel.text = "5 phút trước" }
                        1 -> { prefs.setReminderMinutes(15); binding.tvReminderMinutesLabel.text = "15 phút trước" }
                        2 -> { prefs.setReminderMinutes(30); binding.tvReminderMinutesLabel.text = "30 phút trước" }
                        3 -> startActivity(Intent(requireContext(), LocationReminderActivity::class.java))
                    }
                }
                .show()
        }

        binding.rowBackup.setOnClickListener {
            Toast.makeText(requireContext(), "Đã lưu bản sao dữ liệu trên thiết bị!", Toast.LENGTH_SHORT).show()
        }

        binding.rowLanguage.setOnClickListener {
            Toast.makeText(requireContext(), "Ngôn ngữ hiện tại: Tiếng Việt", Toast.LENGTH_SHORT).show()
        }

        binding.rowTestEventAlert.setOnClickListener {
            triggerTestEventAlert()
        }

        binding.rowAbout.setOnClickListener {
            val items = arrayOf(
                "🏆 Bảng xếp hạng tháng & Đổi quà",
                "🧪 Test cảnh báo sự kiện (sau 5 giây)",
                "Xem Thông báo & Widget (Màn hình 19)",
                "Xem Nhắc theo địa điểm (Màn hình 17)",
                "Xem Kế hoạch hôm nay AI (Màn hình 15)"
            )
            AlertDialog.Builder(requireContext())
                .setTitle("TaskFlow · Nhóm 18 (v1.0.0)")
                .setItems(items) { _, which ->
                    when (which) {
                        0 -> startActivity(Intent(requireContext(), LeaderboardGiftsActivity::class.java))
                        1 -> triggerTestEventAlert()
                        2 -> startActivity(Intent(requireContext(), WidgetPreviewActivity::class.java))
                        3 -> startActivity(Intent(requireContext(), LocationReminderActivity::class.java))
                        4 -> startActivity(Intent(requireContext(), AiScheduleActivity::class.java))
                    }
                }
                .setPositiveButton("Đóng", null)
                .show()
        }

        binding.rowLogout.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc chắn muốn đăng xuất khỏi tài khoản?")
                .setPositiveButton("Đăng xuất") { _, _ ->
                    prefs.clearSession()
                    val intent = Intent(requireContext(), LoginActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                }
                .setNegativeButton("Hủy", null)
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        val saved = prefs.getUserName()
        binding.tvUserName.text = when {
            saved.isNullOrBlank() || saved.equals("Vũ", ignoreCase = true) -> "Huỳnh Công Vũ"
            else -> saved
        }
        val photoUrl = prefs.getUserPhotoUrl()
        val fallbackAvatar = AvatarHelper.getAvatarRes(prefs.getAvatarIndex())
        if (photoUrl.isNotBlank()) {
            binding.ivSettingsAvatar.load(photoUrl) {
                crossfade(true)
                transformations(CircleCropTransformation())
                placeholder(fallbackAvatar)
                error(fallbackAvatar)
            }
        } else {
            binding.ivSettingsAvatar.setImageResource(fallbackAvatar)
        }
    }

    private fun updateThemeSelectionUi(mode: Int) {
        val ctx = requireContext()
        fun styleOption(box: LinearLayout, icon: ImageView, label: TextView, selected: Boolean) {
            box.setBackgroundResource(if (selected) R.drawable.bg_theme_option_selected else R.drawable.bg_theme_option_unselected)
            val color = ContextCompat.getColor(ctx, if (selected) R.color.primary else R.color.text_secondary)
            icon.setColorFilter(color)
            label.setTextColor(color)
            label.typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        styleOption(binding.optThemeLight, binding.ivThemeLight, binding.tvThemeLight, mode == SharedPrefsManager.THEME_LIGHT)
        styleOption(binding.optThemeDark, binding.ivThemeDark, binding.tvThemeDark, mode == SharedPrefsManager.THEME_DARK)
    }

    private fun triggerTestEventAlert() {
        val ctx = requireContext()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        continueTestEventAlertAfterNotificationPerm()
    }

    private fun continueTestEventAlertAfterNotificationPerm() {
        val ctx = requireContext()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                Toast.makeText(ctx, "Vui lòng bật quyền 'Báo thức & lời nhắc' cho TaskFlow!", Toast.LENGTH_LONG).show()
                startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:${ctx.packageName}")
                    )
                )
                return
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!nm.canUseFullScreenIntent()) {
                Toast.makeText(ctx, "Vui lòng bật quyền 'Hiển thị toàn màn hình' cho TaskFlow!", Toast.LENGTH_LONG).show()
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:${ctx.packageName}")
                    )
                )
                return
            }
        }

        com.example.taskflow.notifications.EventReminderScheduler.scheduleTestAlertIn5Seconds(ctx)
        Toast.makeText(
            ctx,
            "⏰ Đã hẹn cảnh báo sau 5 giây! Hãy bấm nút Home (hoặc khóa màn hình) để xem màn hình tự bung.",
            Toast.LENGTH_LONG
        ).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
