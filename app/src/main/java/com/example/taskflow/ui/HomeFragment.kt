package com.example.taskflow.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import coil.load
import coil.transform.CircleCropTransformation
import com.example.taskflow.MainActivity
import com.example.taskflow.R
import com.example.taskflow.data.AiVoiceSpeaker
import com.example.taskflow.data.AvatarHelper
import com.example.taskflow.data.GeminiTaskParser
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.Task
import com.example.taskflow.databinding.FragmentHomeBinding
import com.example.taskflow.notifications.EventReminderScheduler
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: TaskViewModel
    private lateinit var taskAdapter: TaskAdapter
    private val selectedCalendar = Calendar.getInstance()
    private var allTasksList: List<Task> = emptyList()

    private val dayLabels = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

    private val eventList = listOf(
        "🏋️ Hít đất 15 cái" to 20,
        "🥤 Uống 1 ly nước ấm" to 10,
        "📖 Đọc 10 trang sách" to 25,
        "🧘 Hít thở sâu 2 phút" to 15,
        "🚶 Đi bộ nhẹ nhàng 5 phút" to 20,
        "💧 Uống thêm 250ml nước" to 10,
        "✍️ Viết 3 điều biết ơn hôm nay" to 15
    )
    private var currentEventIndex = 0
    private var voiceSpeaker: AiVoiceSpeaker? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel = ViewModelProvider(requireActivity())[TaskViewModel::class.java]
        voiceSpeaker = AiVoiceSpeaker(requireContext())
        EventReminderScheduler.scheduleDaily21hSummary(requireContext())

        taskAdapter = TaskAdapter(
            tasks = emptyList(),
            onTaskCheckChanged = { task, isChecked ->
                viewModel.toggleTaskComplete(task, isChecked)
                if (isChecked) {
                    val newStreak = SharedPrefsManager(requireContext()).recordTaskCompletedForStreak()
                    binding.tvStreakBadge.text = "🔥 $newStreak"
                    if (SharedPrefsManager(requireContext()).isAiRoastMode()) {
                        android.widget.Toast.makeText(
                            requireContext(),
                            "Ồ nay cũng biết làm việc cơ à? Tạm duyệt, làm tiếp việc sau đi.",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onTaskClicked = { task ->
                val intent = Intent(requireContext(), TaskDetailActivity::class.java)
                intent.putExtra("TASK_ID", task.id)
                startActivity(intent)
            }
        )

        binding.recyclerTasks.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = taskAdapter
        }

        renderWeekStrip()

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.tasks.collect { tasks ->
                allTasksList = tasks
                filterTasksForSelectedDay()
            }
        }

        binding.btnRandomEvent.setOnClickListener {
            currentEventIndex = (currentEventIndex + 1) % eventList.size
            val (title, pts) = eventList[currentEventIndex]
            binding.tvEventTaskTitle.text = title
            binding.tvEventRewardBadge.text = "+$pts điểm"
        }

        binding.btnFocusEvent.setOnClickListener {
            val (title, pts) = eventList[currentEventIndex]
            val intent = Intent(requireContext(), EventExecutionActivity::class.java).apply {
                putExtra("EVENT_TITLE", title)
                putExtra("EVENT_POINTS", pts)
            }
            startActivity(intent)
        }

        binding.tvMonthlyPointsChip.setOnClickListener {
            startActivity(Intent(requireContext(), LeaderboardActivity::class.java))
        }

        binding.btnDailyRoastSummary.setOnClickListener {
            runDailyRoastSummary()
        }

        binding.btnOpenRewardShop.setOnClickListener {
            startActivity(Intent(requireContext(), RewardShopActivity::class.java))
        }

        binding.fabAddTask.setOnClickListener {
            val intent = Intent(requireContext(), AddTaskActivity::class.java)
            intent.putExtra("PREFILL_DATE", selectedCalendar.timeInMillis)
            startActivity(intent)
        }

        binding.fabAddTask.setOnLongClickListener {
            showAiQuickAddSheet()
            true
        }

        binding.bannerAiSuggestion.setOnClickListener {
            showAiQuickAddSheet()
        }

        binding.cardHeroProgress.setOnClickListener {
            startActivity(Intent(requireContext(), AiScheduleActivity::class.java))
        }

        binding.ivUserAvatar.setOnClickListener {
            (activity as? MainActivity)?.navigateToTab(R.id.nav_settings)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadTasks()
        val prefs = SharedPrefsManager(requireContext())
        binding.tvGreeting.text = "Chào buổi sáng, ${prefs.getDisplayName()}!"
        val photoUrl = prefs.getUserPhotoUrl()
        val fallbackAvatar = AvatarHelper.getAvatarRes(prefs.getAvatarIndex())
        if (photoUrl.isNotBlank()) {
            binding.ivUserAvatar.load(photoUrl) {
                crossfade(true)
                transformations(CircleCropTransformation())
                placeholder(fallbackAvatar)
                error(fallbackAvatar)
            }
        } else {
            binding.ivUserAvatar.setImageResource(fallbackAvatar)
        }

        val db = com.example.taskflow.data.TaskDatabaseHelper(requireContext())
        val email = prefs.getEffectiveUserId()
        val monthlyPts = db.getUserMonthlyPoints(email)
        binding.tvMonthlyPointsChip.text = "🏆 $monthlyPts đ"
        binding.tvStreakBadge.text = "🔥 ${prefs.getStreakCount()}"

        val df = SimpleDateFormat("EEEE, dd 'tháng' MM", Locale("vi", "VN"))
        binding.tvDateSubtitle.text = df.format(Calendar.getInstance().time).replaceFirstChar { it.uppercase() }
    }

    private fun showAiQuickAddSheet() {
        val sheet = AiQuickAddBottomSheet {
            viewModel.loadTasks()
        }
        sheet.show(parentFragmentManager, "AiQuickAddBottomSheet")
    }

    private fun getWeekDays(): List<Calendar> {
        val monday = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            var dow = get(Calendar.DAY_OF_WEEK)
            if (dow == Calendar.SUNDAY) dow = 7 else dow -= 1
            add(Calendar.DAY_OF_MONTH, -(dow - 1))
        }
        val list = mutableListOf<Calendar>()
        for (i in 0 until 7) {
            list.add(monday.clone() as Calendar)
            monday.add(Calendar.DAY_OF_MONTH, 1)
        }
        return list
    }

    private fun renderWeekStrip() {
        val container = binding.weekStripContainer
        container.removeAllViews()
        val ctx = requireContext()
        val d = resources.displayMetrics.density

        val weekDays = getWeekDays()

        weekDays.forEachIndexed { index, cal ->
            val isSelected = isSameDay(cal, selectedCalendar)
            val pill = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(0, (10 * d).toInt(), 0, (10 * d).toInt())
                setBackgroundResource(if (isSelected) R.drawable.bg_btn_primary else R.drawable.bg_card_rounded)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins((4 * d).toInt(), 0, (4 * d).toInt(), 0)
                }
                setOnClickListener {
                    selectedCalendar.timeInMillis = cal.timeInMillis
                    renderWeekStrip()
                    filterTasksForSelectedDay()
                }
            }

            val tvDay = TextView(ctx).apply {
                text = dayLabels[index]
                textSize = 12f
                setTextColor(if (isSelected) Color.parseColor("#E0E7FF") else Color.parseColor("#64748B"))
                gravity = Gravity.CENTER
            }

            val tvNum = TextView(ctx).apply {
                text = cal.get(Calendar.DAY_OF_MONTH).toString()
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (isSelected) Color.WHITE else Color.parseColor("#0F172A"))
                gravity = Gravity.CENTER
                setPadding(0, (4 * d).toInt(), 0, 0)
            }

            pill.addView(tvDay)
            pill.addView(tvNum)
            container.addView(pill)
        }
    }

    private fun filterTasksForSelectedDay() {
        val filtered = allTasksList.filter { isSameDay(it.date, selectedCalendar.timeInMillis) }
        taskAdapter.updateTasks(filtered)

        val total = filtered.size
        val completed = filtered.count { it.isCompleted }
        binding.tvTodayCountBadge.text = total.toString()
        binding.tvProgressRatio.text = "$completed/$total"
        binding.circularProgressToday.progress = if (total > 0) (completed.toFloat() / total.toFloat()) else 0f
    }

    private fun isSameDay(m1: Long, m2: Long): Boolean {
        val c1 = Calendar.getInstance().apply { timeInMillis = m1 }
        val c2 = Calendar.getInstance().apply { timeInMillis = m2 }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
                c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }

    private fun isSameDay(c1: Calendar, c2: Calendar): Boolean {
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
                c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }

    private fun runDailyRoastSummary() {
        val prefs = SharedPrefsManager(requireContext())
        val todayCal = Calendar.getInstance()
        val todayTasks = allTasksList.filter { t ->
            val tc = Calendar.getInstance().apply { timeInMillis = t.date }
            tc.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
                tc.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)
        }
        val done = todayTasks.count { it.isCompleted }
        val total = todayTasks.size
        val pendingTitles = todayTasks.filter { !it.isCompleted }.map { it.title }
        val persona = prefs.getSelectedAiPersona()

        binding.btnDailyRoastSummary.isEnabled = false
        binding.btnDailyRoastSummary.text = "⏳ Đang tổng kết..."

        viewLifecycleOwner.lifecycleScope.launch {
            val summary = GeminiTaskParser.generateDailyRoastSummary(done, total, pendingTitles, persona)
            if (!isAdded || _binding == null) return@launch
            binding.btnDailyRoastSummary.isEnabled = true
            binding.btnDailyRoastSummary.text = "📊 Nghe AI tổng kết"

            voiceSpeaker?.speak(summary)
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("📊 Tổng kết cuối ngày ($done/$total việc)")
                .setMessage(summary)
                .setPositiveButton("🔊 Nghe lại") { _, _ -> voiceSpeaker?.speak(summary) }
                .setNegativeButton("Đóng", null)
                .show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        voiceSpeaker?.shutdown()
        voiceSpeaker = null
        _binding = null
    }
}
