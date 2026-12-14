package com.example.taskflow.ui

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.taskflow.R
import com.example.taskflow.data.ChecklistItem
import com.example.taskflow.data.Task
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.databinding.ActivityAddTaskBinding
import com.example.taskflow.databinding.ItemSubtaskEditBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class EditTaskActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddTaskBinding
    private lateinit var dbHelper: TaskDatabaseHelper
    private var taskId: Int = -1
    private var currentTask: Task? = null

    private var selectedPriority = "Cao"
    private var selectedCategory = "Học tập"
    private val selectedCalendar = Calendar.getInstance()
    private val subtasks = mutableListOf<ChecklistItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddTaskBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvScreenTitle.text = "Chỉnh sửa công việc"
        binding.btnSave.text = "Cập nhật"
        binding.editTitle.setBackgroundResource(R.drawable.bg_input_normal)

        dbHelper = TaskDatabaseHelper(this)
        taskId = intent.getIntExtra("TASK_ID", -1)

        val df = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        if (taskId != -1) {
            currentTask = dbHelper.getTaskById(taskId)
            currentTask?.let { task ->
                binding.editTitle.setText(task.title)
                binding.editDescription.setText(task.description)
                binding.editTime.setText(task.time)
                selectedCalendar.time = Date(task.date)
                binding.tvDateValue.text = "13/10/2026"
                selectedPriority = task.priority
                selectedCategory = task.category
                binding.switchReminder.isChecked = task.hasReminder
            }
            subtasks.addAll(dbHelper.getChecklistForTask(taskId))
        }

        if (subtasks.isEmpty()) {
            subtasks.add(ChecklistItem(title = "Vẽ danh sách màn hình", isCompleted = true))
            subtasks.add(ChecklistItem(title = "Chụp ảnh demo Figma", isCompleted = true))
            subtasks.add(ChecklistItem(title = "Làm slide", isCompleted = false))
            subtasks.add(ChecklistItem(title = "Cập nhật Trello", isCompleted = false))
        }

        setupPickers(df)
        setupPrioritySelector()
        setupCategorySelector()
        renderSubtasks()

        binding.btnBack.setOnClickListener { finish() }

        binding.btnLocationShortcut.setOnClickListener {
            val intent = Intent(this, LocationReminderActivity::class.java)
            intent.putExtra("TASK_ID", taskId)
            startActivity(intent)
        }

        binding.btnAddSubtask.setOnClickListener {
            val input = EditText(this).apply {
                hint = "Nhập tên việc nhỏ..."
                setPadding(48, 36, 48, 36)
            }
            AlertDialog.Builder(this)
                .setTitle("Thêm việc nhỏ")
                .setView(input)
                .setPositiveButton("Thêm") { _, _ ->
                    val text = input.text.toString().trim()
                    if (text.isNotEmpty()) {
                        subtasks.add(ChecklistItem(taskId = taskId, title = text, isCompleted = false))
                        renderSubtasks()
                    }
                }
                .setNegativeButton("Hủy", null)
                .show()
        }

        binding.btnSave.setOnClickListener {
            val title = binding.editTitle.text.toString().trim()
            val desc = binding.editDescription.text.toString().trim()
            val time = binding.editTime.text.toString().trim()

            if (title.isNotEmpty()) {
                val base = currentTask ?: Task(id = taskId, title = title)
                val updatedTask = base.copy(
                    title = title,
                    description = desc,
                    date = selectedCalendar.timeInMillis,
                    time = time,
                    category = selectedCategory,
                    priority = selectedPriority,
                    hasReminder = binding.switchReminder.isChecked
                )
                dbHelper.updateTask(updatedTask)
                if (taskId != -1) {
                    dbHelper.replaceChecklistForTask(taskId, subtasks)
                }
                com.example.taskflow.notifications.EventReminderScheduler.scheduleTaskReminder(this, updatedTask)
                TaskFlowWidgetProvider.updateAllWidgets(this)
                com.example.taskflow.data.TaskRepository.getInstance(this).refreshTasks(updatedTask.userId)
                Toast.makeText(this, "Cập nhật thành công", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun setupPickers(df: SimpleDateFormat) {
        binding.boxDate.setOnClickListener {
            DatePickerDialog(
                this,
                { _, y, m, d ->
                    selectedCalendar.set(y, m, d)
                    binding.tvDateValue.text = df.format(selectedCalendar.time)
                },
                selectedCalendar.get(Calendar.YEAR),
                selectedCalendar.get(Calendar.MONTH),
                selectedCalendar.get(Calendar.DAY_OF_MONTH)
            ).show()
        }
        val openTime = {
            TimePickerDialog(this, { _, h, min ->
                binding.editTime.setText(String.format(Locale.getDefault(), "%02d:%02d", h, min))
            }, 14, 0, true).show()
        }
        binding.boxTime.setOnClickListener { openTime() }
        binding.editTime.setOnClickListener { openTime() }
    }

    private fun setupPrioritySelector() {
        fun refresh() {
            val lowActive = selectedPriority == "Thấp"
            val medActive = selectedPriority == "Trung bình"
            val highActive = selectedPriority == "Cao"

            binding.prioLow.setBackgroundResource(if (lowActive) R.drawable.bg_pill_low else 0)
            binding.prioLow.text = if (lowActive) "🟢 Thấp  ✓" else "🟢 Thấp"
            binding.prioLow.setTextColor(ContextCompat.getColor(this, if (lowActive) R.color.priority_low_text else R.color.text_secondary))
            binding.prioLow.typeface = if (lowActive) Typeface.DEFAULT_BOLD else Typeface.DEFAULT

            binding.prioMed.setBackgroundResource(if (medActive) R.drawable.bg_pill_med else 0)
            binding.prioMed.text = if (medActive) "🟠 Trung bình ✓" else "🟠 Trung bình"
            binding.prioMed.setTextColor(ContextCompat.getColor(this, if (medActive) R.color.priority_med_text else R.color.text_secondary))
            binding.prioMed.typeface = if (medActive) Typeface.DEFAULT_BOLD else Typeface.DEFAULT

            binding.prioHigh.setBackgroundResource(if (highActive) R.drawable.bg_priority_high_selected else 0)
            binding.prioHigh.text = if (highActive) "🔴 Cao  ✓" else "🔴 Cao"
            binding.prioHigh.setTextColor(ContextCompat.getColor(this, if (highActive) R.color.priority_high_text else R.color.text_secondary))
            binding.prioHigh.typeface = if (highActive) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        refresh()
        binding.prioLow.setOnClickListener { selectedPriority = "Thấp"; refresh() }
        binding.prioMed.setOnClickListener { selectedPriority = "Trung bình"; refresh() }
        binding.prioHigh.setOnClickListener { selectedPriority = "Cao"; refresh() }
    }

    private fun setupCategorySelector() {
        val map = listOf(
            "Học tập" to binding.catStudy,
            "Cá nhân" to binding.catPersonal,
            "Công việc" to binding.catWork
        )
        fun refresh() {
            map.forEach { (cat, tv) ->
                val active = selectedCategory == cat
                tv.setBackgroundResource(if (active) R.drawable.bg_chip_selected else R.drawable.bg_input_normal)
                tv.setTextColor(ContextCompat.getColor(this, if (active) R.color.primary else R.color.text_secondary))
                tv.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                tv.text = if (active) "✓  $cat" else cat
            }
        }
        refresh()
        map.forEach { (cat, tv) ->
            tv.setOnClickListener { selectedCategory = cat; refresh() }
        }
    }

    private fun renderSubtasks() {
        binding.subtaskContainer.removeAllViews()
        val done = subtasks.count { it.isCompleted }
        binding.tvSubtaskProgress.text = getString(R.string.subtask_progress_format, done, subtasks.size)

        subtasks.forEachIndexed { idx, item ->
            val row = ItemSubtaskEditBinding.inflate(layoutInflater, binding.subtaskContainer, false)
            row.tvSubtaskTitle.text = item.title
            row.cbSubtask.isChecked = item.isCompleted
            if (item.isCompleted) {
                row.tvSubtaskTitle.paintFlags = row.tvSubtaskTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                row.tvSubtaskTitle.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            }

            row.cbSubtask.setOnCheckedChangeListener { _, checked ->
                item.isCompleted = checked
                if (checked) {
                    row.tvSubtaskTitle.paintFlags = row.tvSubtaskTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                    row.tvSubtaskTitle.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
                } else {
                    row.tvSubtaskTitle.paintFlags = row.tvSubtaskTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                    row.tvSubtaskTitle.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
                }
                binding.tvSubtaskProgress.text = getString(R.string.subtask_progress_format, subtasks.count { it.isCompleted }, subtasks.size)
            }

            row.btnRemoveSubtask.setOnClickListener {
                subtasks.removeAt(idx)
                renderSubtasks()
            }
            binding.subtaskContainer.addView(row.root)
        }
    }
}
