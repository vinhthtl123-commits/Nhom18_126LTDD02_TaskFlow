package com.example.taskflow.ui

import android.app.AlertDialog
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.taskflow.R
import com.example.taskflow.data.ChecklistItem
import com.example.taskflow.data.GeminiTaskParser
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.Task
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.data.TaskRepository
import com.example.taskflow.databinding.ActivityTaskDetailBinding
import com.example.taskflow.notifications.StickyTaskNotificationHelper
import kotlinx.coroutines.launch
import com.example.taskflow.databinding.DialogDeleteTaskBinding
import com.example.taskflow.databinding.ItemSubtaskEditBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class TaskDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTaskDetailBinding
    private lateinit var dbHelper: TaskDatabaseHelper
    private var taskId: Int = -1
    private var currentTask: Task? = null
    private var countdownTimer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTaskDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = TaskDatabaseHelper(this)
        binding.btnBack.setOnClickListener { finish() }
    }

    private fun startRemainingCountdown() {
        countdownTimer?.cancel()
        val task = currentTask ?: return

        val dueCalendar = Calendar.getInstance().apply {
            timeInMillis = task.date
            val parts = task.time.split(":")
            if (parts.size == 2) {
                set(Calendar.HOUR_OF_DAY, parts[0].toIntOrNull() ?: 8)
                set(Calendar.MINUTE, parts[1].toIntOrNull() ?: 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }

        val dueMillis = dueCalendar.timeInMillis
        val nowMillis = System.currentTimeMillis()
        val diffMillis = dueMillis - nowMillis

        if (diffMillis <= 0) {
            binding.tvCountdown.text = "00:00:00"
            binding.tvOverdueStatus.text = "⚠️ Đã quá hạn!"
            binding.tvOverdueStatus.visibility = View.VISIBLE
            return
        } else {
            binding.tvOverdueStatus.visibility = View.GONE
        }

        countdownTimer = object : CountDownTimer(diffMillis, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val totalSec = millisUntilFinished / 1000L
                val days = totalSec / (3600L * 24L)
                val h = (totalSec % (3600L * 24L)) / 3600L
                val m = (totalSec % 3600L) / 60L
                val s = totalSec % 60L
                binding.tvCountdown.text = if (days > 0) {
                    String.format(Locale.getDefault(), "%d ngày %02d:%02d:%02d", days, h, m, s)
                } else {
                    String.format(Locale.getDefault(), "%02d:%02d:%02d", h, m, s)
                }
            }

            override fun onFinish() {
                binding.tvCountdown.text = "00:00:00"
                binding.tvOverdueStatus.text = "⚠️ Đã quá hạn!"
                binding.tvOverdueStatus.visibility = View.VISIBLE
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        taskId = intent.getIntExtra("TASK_ID", -1)
        loadTaskDetails()

        binding.btnEdit.setOnClickListener {
            val intent = Intent(this, EditTaskActivity::class.java)
            intent.putExtra("TASK_ID", taskId)
            startActivity(intent)
        }

        binding.btnDelete.setOnClickListener {
            showDeleteConfirmationDialog()
        }

        binding.btnPomodoro.setOnClickListener {
            val intent = Intent(this, PomodoroActivity::class.java).apply {
                putExtra("TASK_ID", taskId)
                putExtra("TASK_TITLE", currentTask?.title ?: "")
                putExtra("TASK_CATEGORY", currentTask?.category ?: "Học tập")
            }
            startActivity(intent)
        }

        binding.btnFocusModeGuard.setOnClickListener {
            val intent = Intent(this, FocusModeActivity::class.java).apply {
                putExtra("TASK_ID", taskId)
                putExtra("TASK_TITLE", currentTask?.title ?: "")
            }
            startActivity(intent)
        }

        binding.btnAiBreakdown.setOnClickListener {
            val task = currentTask ?: return@setOnClickListener
            binding.btnAiBreakdown.isEnabled = false
            binding.btnAiBreakdown.text = "⏳ AI đang chia nhỏ việc..."
            lifecycleScope.launch {
                val isRoast = SharedPrefsManager(this@TaskDetailActivity).isAiRoastMode()
                val (steps, reply) = GeminiTaskParser.breakdownSubtasks(task.title, task.description, isRoast)
                val existing = dbHelper.getChecklistForTask(task.id).toMutableList()
                for (step in steps) {
                    existing.add(ChecklistItem(taskId = task.id, title = step, isCompleted = false))
                }
                dbHelper.replaceChecklistForTask(task.id, existing)
                loadTaskDetails()
                binding.btnAiBreakdown.isEnabled = true
                binding.btnAiBreakdown.text = "✨ Lười quá, chia nhỏ giùm"
                Toast.makeText(this@TaskDetailActivity, reply, Toast.LENGTH_LONG).show()
            }
        }

        binding.switchDetailStickyPin.setOnCheckedChangeListener { _, isChecked ->
            val task = currentTask ?: return@setOnCheckedChangeListener
            if (isChecked) {
                StickyTaskNotificationHelper.showStickyNotification(this, task)
                Toast.makeText(this, "📌 Đã ghim công việc lên thanh thông báo!", Toast.LENGTH_SHORT).show()
            } else {
                StickyTaskNotificationHelper.cancelStickyNotification(this, task.id)
                Toast.makeText(this, "Đã gỡ ghim thông báo.", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnOpenNotesAttachments.setOnClickListener {
            val intent = Intent(this, TaskNotesActivity::class.java)
            intent.putExtra("TASK_ID", taskId)
            startActivity(intent)
        }

        binding.tvDescription.setOnClickListener {
            val intent = Intent(this, TaskNotesActivity::class.java)
            intent.putExtra("TASK_ID", taskId)
            startActivity(intent)
        }

        binding.btnMarkComplete.setOnClickListener {
            currentTask?.let { task ->
                task.isCompleted = !task.isCompleted
                task.status = if (task.isCompleted) "Hoàn thành" else "Đang làm"
                dbHelper.updateTask(task)
                TaskRepository.getInstance(this).refreshTasks(task.userId)
                Toast.makeText(
                    this,
                    if (task.isCompleted) "Đã đánh dấu hoàn thành!" else "Đã mở lại công việc",
                    Toast.LENGTH_SHORT
                ).show()
                finish()
            }
        }
    }

    private fun loadTaskDetails() {
        val task = if (taskId != -1) dbHelper.getTaskById(taskId) else dbHelper.getAllTasks().firstOrNull()
        currentTask = task ?: return
        taskId = task.id

        binding.tvTitle.text = task.title
        binding.tvDescription.text = task.description.ifBlank {
            "Chi tiết công việc và ghi chú tiến độ thực hiện."
        }
        val df = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        binding.tvTime.text = "${df.format(java.util.Date(task.date))} – ${task.time}"
        binding.tvCategoryValue.text = task.category
        binding.tvStatusPill.text = when {
            task.isCompleted -> "Hoàn thành ▾"
            task.status == "Đang làm" -> "Đang làm ▾"
            else -> "Mới ▾"
        }
        binding.tvStatusPill.setOnClickListener { showStatusDialog() }
        binding.tvMarkCompleteLabel.text = if (task.isCompleted) "Đã hoàn thành" else "Đánh dấu hoàn thành"

        startRemainingCountdown()

        when (task.priority) {
            "Cao" -> {
                binding.tvPriorityValue.text = "Cao"
                binding.tvPriorityValue.setBackgroundResource(R.drawable.bg_pill_high)
                binding.tvPriorityValue.setTextColor(ContextCompat.getColor(this, R.color.priority_high_text))
            }
            "Trung bình" -> {
                binding.tvPriorityValue.text = "Trung bình"
                binding.tvPriorityValue.setBackgroundResource(R.drawable.bg_pill_med)
                binding.tvPriorityValue.setTextColor(ContextCompat.getColor(this, R.color.priority_med_text))
            }
            else -> {
                binding.tvPriorityValue.text = "Thấp"
                binding.tvPriorityValue.setBackgroundResource(R.drawable.bg_pill_low)
                binding.tvPriorityValue.setTextColor(ContextCompat.getColor(this, R.color.priority_low_text))
            }
        }

        renderChecklist()
    }
    // SV03 - Huỳnh Công Vũ: cập nhật trạng thái công việc (Mới / Đang làm / Hoàn thành)
    private fun showStatusDialog() {
        // Lấy công việc đang mở, không có thì dừng
        val task = currentTask ?: return

        // labels: chữ hiện cho người dùng, values: giá trị lưu trong SQLite
        val labels = arrayOf("Mới", "Đang làm", "Hoàn thành")
        val values = arrayOf("Chưa hoàn thành", "Đang làm", "Hoàn thành")

        // Vị trí trạng thái hiện tại để đánh dấu sẵn, không tìm thấy thì chọn "Mới"
        val current = if (task.isCompleted) 2 else values.indexOf(task.status).coerceAtLeast(0)

        AlertDialog.Builder(this)
            .setTitle("Cập nhật trạng thái")
            .setSingleChoiceItems(labels, current) { dialog, which ->
                // which: vị trí được chọn (0 = Mới, 1 = Đang làm, 2 = Hoàn thành)
                task.status = values[which]
                task.isCompleted = which == 2

                dbHelper.updateTask(task)                                      // Lưu vào SQLite
                TaskRepository.getInstance(this).refreshTasks(task.userId)     // Làm mới danh sách
                TaskFlowWidgetProvider.updateAllWidgets(this)                  // Cập nhật widget
                loadTaskDetails()                                              // Hiện trạng thái mới
                dialog.dismiss()                                               // Đóng hộp thoại
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
    private fun renderChecklist() {
        binding.checklistContainer.removeAllViews()
        val items = dbHelper.getChecklistForTask(taskId)
        val total = items.size
        val completed = items.count { it.isCompleted }
        binding.tvChecklistRatio.text = "$completed/$total"
        binding.progressSubtasks.progress = if (total > 0) (completed * 100) / total else 0

        binding.btnAddSubtaskDetail.setOnClickListener {
            val input = EditText(this).apply {
                hint = "Nhập tên việc nhỏ..."
                setPadding(48, 36, 48, 36)
            }
            AlertDialog.Builder(this)
                .setTitle("Thêm việc nhỏ")
                .setView(input)
                .setPositiveButton("Thêm") { _, _ ->
                    val title = input.text.toString().trim()
                    if (title.isNotEmpty()) {
                        val newChecklist = items.toMutableList().apply {
                            add(ChecklistItem(taskId = taskId, title = title, isCompleted = false))
                        }
                        dbHelper.replaceChecklistForTask(taskId, newChecklist)
                        TaskRepository.getInstance(this).refreshTasks(currentTask?.userId ?: "default_user")
                        renderChecklist()
                    }
                }
                .setNegativeButton("Hủy", null)
                .show()
        }

        for ((index, item) in items.withIndex()) {
            val row = ItemSubtaskEditBinding.inflate(layoutInflater, binding.checklistContainer, false)
            row.tvSubtaskTitle.text = item.title
            applyStrike(row, item.isCompleted)
            row.cbSubtask.isChecked = item.isCompleted
            row.cbSubtask.setOnCheckedChangeListener { _, isChecked ->
                item.isCompleted = isChecked
                dbHelper.updateChecklistItem(item)
                applyStrike(row, isChecked)
                renderChecklist()
                TaskRepository.getInstance(this).refreshTasks(currentTask?.userId ?: "default_user")
            }
            row.btnRemoveSubtask.visibility = View.VISIBLE
            row.btnRemoveSubtask.setOnClickListener {
                val updated = items.toMutableList().apply { removeAt(index) }
                dbHelper.replaceChecklistForTask(taskId, updated)
                TaskRepository.getInstance(this).refreshTasks(currentTask?.userId ?: "default_user")
                renderChecklist()
            }
            binding.checklistContainer.addView(row.root)
        }
    }

    private fun applyStrike(row: ItemSubtaskEditBinding, checked: Boolean) {
        if (checked) {
            row.tvSubtaskTitle.paintFlags = row.tvSubtaskTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            row.tvSubtaskTitle.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        } else {
            row.tvSubtaskTitle.paintFlags = row.tvSubtaskTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            row.tvSubtaskTitle.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
        }
    }

    private fun showDeleteConfirmationDialog() {
        val dialog = Dialog(this)
        val dialogBinding = DialogDeleteTaskBinding.inflate(layoutInflater)
        dialog.setContentView(dialogBinding.root)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        val width = (resources.displayMetrics.widthPixels * 0.88f).toInt()
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)

        dialogBinding.btnCancelDelete.setOnClickListener {
            dialog.dismiss()
        }
        dialogBinding.btnConfirmDelete.setOnClickListener {
            if (taskId != -1) {
                val userId = currentTask?.userId ?: "default_user"
                dbHelper.deleteTask(taskId)
                com.example.taskflow.notifications.EventReminderScheduler.cancelReminder(this, taskId)
                TaskFlowWidgetProvider.updateAllWidgets(this)
                TaskRepository.getInstance(this).refreshTasks(userId)
            }
            dialog.dismiss()
            Toast.makeText(this, "Đã xóa công việc", Toast.LENGTH_SHORT).show()
            finish()
        }
        dialog.show()
    }

    override fun onDestroy() {
        super.onDestroy()
        countdownTimer?.cancel()
    }
}
