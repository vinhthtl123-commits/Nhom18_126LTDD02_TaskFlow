package com.example.taskflow.ui

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.taskflow.R
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.Task
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.data.TaskRepository
import com.example.taskflow.databinding.ActivityAiScheduleBinding
import com.example.taskflow.notifications.EventReminderScheduler

class AiScheduleActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAiScheduleBinding
    private lateinit var dbHelper: TaskDatabaseHelper
    private var userId: String = "default_user"
    private var scheduledTasks: List<Task> = emptyList()

    private data class TimelineRow(
        val hour: String,
        val blockTitle: String? = null,
        val blockMeta: String? = null,
        val priorityText: String? = null,
        val bgColorRes: Int = 0,
        val barColorHex: String = "#5B57F4",
        val isBreak: Boolean = false,
        val extraHeightDp: Int = 0
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAiScheduleBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = TaskDatabaseHelper(this)
        userId = SharedPrefsManager(this).getLoggedInUserEmail().ifBlank { "default_user" }

        binding.btnBackSchedule.setOnClickListener { finish() }

        loadAndRenderTasks(optimizeSlots = false)

        binding.btnRegenerate.setOnClickListener {
            loadAndRenderTasks(optimizeSlots = true)
            Toast.makeText(this, "✨ TaskFlow AI đã tối ưu lại khung giờ theo mức ưu tiên!", Toast.LENGTH_SHORT).show()
        }

        binding.btnApplySchedule.setOnClickListener {
            for (task in scheduledTasks) {
                dbHelper.updateTask(task)
                EventReminderScheduler.scheduleTaskReminder(this, task)
            }
            TaskRepository.getInstance(this).refreshTasks(userId)
            TaskFlowWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "✅ Đã áp dụng & lưu kế hoạch hôm nay!", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun loadAndRenderTasks(optimizeSlots: Boolean) {
        val pending = dbHelper.getAllTasks(userId).filter { !it.isCompleted }
        val sorted = if (optimizeSlots) {
            pending.sortedWith(
                compareBy<Task> {
                    when (it.priority) {
                        "Cao" -> 1
                        "Trung bình" -> 2
                        else -> 3
                    }
                }.thenBy { it.time }
            )
        } else {
            pending
        }

        val optimalSlots = listOf("08:00", "09:30", "11:00", "14:00", "15:30", "17:00", "19:30", "20:30")
        scheduledTasks = sorted.mapIndexed { idx, task ->
            val newTime = if (optimizeSlots && idx < optimalSlots.size) optimalSlots[idx] else task.time
            task.copy(time = newTime)
        }

        renderTimeline()
    }

    private fun renderTimeline() {
        val container = binding.timelineContainer
        container.removeAllViews()
        val d = resources.displayMetrics.density

        if (scheduledTasks.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "🎉 Bạn không còn công việc nào chưa hoàn thành!"
                textSize = 15f
                setPadding(24, 48, 24, 48)
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(this@AiScheduleActivity, R.color.text_secondary))
            }
            container.addView(emptyTv)
            return
        }

        val rows = mutableListOf<TimelineRow>()
        scheduledTasks.forEachIndexed { idx, task ->
            val (bgRes, barHex) = when (task.priority) {
                "Cao" -> R.color.priority_high_bg to "#EF4444"
                "Trung bình" -> R.color.priority_med_bg to "#F59E0B"
                else -> R.color.priority_low_bg to "#10B981"
            }
            rows.add(
                TimelineRow(
                    hour = task.time,
                    blockTitle = task.title,
                    blockMeta = "${task.time} · ${task.category}",
                    priorityText = task.priority,
                    bgColorRes = bgRes,
                    barColorHex = barHex
                )
            )
            if (idx == 1 && scheduledTasks.size > 2) {
                rows.add(
                    TimelineRow(
                        hour = "Nghỉ",
                        blockTitle = "☕ Nghỉ giải lao ngắn (15 phút)",
                        bgColorRes = R.color.priority_low_bg,
                        barColorHex = "#14B8A6",
                        isBreak = true
                    )
                )
            }
        }

        for (item in rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                setPadding(0, (4 * d).toInt(), 0, (10 * d).toInt())
            }

            val tvHour = TextView(this).apply {
                text = item.hour
                textSize = 12.5f
                setTextColor(ContextCompat.getColor(this@AiScheduleActivity, R.color.text_secondary))
                layoutParams = LinearLayout.LayoutParams((48 * d).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = (2 * d).toInt()
                }
            }
            rowLayout.addView(tvHour)

            if (item.blockTitle != null) {
                val block = createScheduleBlock(item, d)
                val blockLp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (6 * d).toInt()
                }
                rowLayout.addView(block, blockLp)
            }
            container.addView(rowLayout)
        }
    }

    private fun createScheduleBlock(item: TimelineRow, d: Float): View {
        val bgShape = GradientDrawable().apply {
            cornerRadius = 12f * d
            setColor(ContextCompat.getColor(this@AiScheduleActivity, item.bgColorRes))
        }
        val barShape = GradientDrawable().apply {
            cornerRadii = floatArrayOf(12f * d, 12f * d, 0f, 0f, 0f, 0f, 12f * d, 12f * d)
            setColor(Color.parseColor(item.barColorHex))
        }
        val layered = LayerDrawable(arrayOf(bgShape, barShape)).apply {
            setLayerWidth(1, (4.5f * d).toInt())
            setLayerGravity(1, Gravity.START or Gravity.FILL_VERTICAL)
        }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = layered
            val vPad = if (item.isBreak) (9 * d).toInt() else (11 * d).toInt()
            setPadding((14 * d).toInt(), vPad, (12 * d).toInt(), vPad + (item.extraHeightDp * d).toInt())
        }

        val tvTitle = TextView(this).apply {
            text = item.blockTitle
            textSize = if (item.isBreak) 13f else 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(
                if (item.isBreak) Color.parseColor("#0D9488")
                else ContextCompat.getColor(this@AiScheduleActivity, R.color.text_primary)
            )
        }
        box.addView(tvTitle)

        if (!item.isBreak && item.blockMeta != null) {
            val metaRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (4 * d).toInt(), 0, 0)
            }
            val tvTime = TextView(this).apply {
                text = item.blockMeta
                textSize = 12.5f
                setTextColor(ContextCompat.getColor(this@AiScheduleActivity, R.color.text_secondary))
            }
            val tvPrio = TextView(this).apply {
                text = "  ●  ${item.priorityText}"
                textSize = 12.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(item.barColorHex))
            }
            metaRow.addView(tvTime)
            metaRow.addView(tvPrio)
            box.addView(metaRow)
        }

        return box
    }
}
