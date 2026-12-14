package com.example.taskflow.ui

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Paint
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
import java.util.Locale

class AddTaskActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddTaskBinding
    private lateinit var databaseHelper: TaskDatabaseHelper

    private var selectedPriority = "Cao"
    private var selectedCategory = "Học tập"
    private val selectedCalendar = Calendar.getInstance()
    private val subtasks = mutableListOf<ChecklistItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddTaskBinding.inflate(layoutInflater)
        setContentView(binding.root)

        databaseHelper = TaskDatabaseHelper(this)

        // Optional AI Quick Add / Calendar prefill
        intent.getStringExtra("PREFILL_TITLE")?.let { binding.editTitle.setText(it) }
        intent.getStringExtra("PREFILL_TIME")?.let { binding.editTime.setText(it) }
        intent.getStringExtra("PREFILL_PRIORITY")?.let { selectedPriority = it }
        intent.getStringExtra("PREFILL_CATEGORY")?.let { selectedCategory = it }

        val prefillDate = intent.getLongExtra("PREFILL_DATE", -1L)
        if (prefillDate != -1L) {
            selectedCalendar.time = java.util.Date(prefillDate)
        }

        setupPickers()
        setupPrioritySelector()
        setupCategorySelector()
        renderSubtasks()

        val df = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        binding.tvDateValue.text = df.format(selectedCalendar.time)

        binding.btnBack.setOnClickListener { finish() }

        binding.btnLocationShortcut.setOnClickListener {
            startActivity(Intent(this, LocationReminderActivity::class.java))
        }

        binding.tvReminderLead.setOnClickListener {
            startActivity(Intent(this, LocationReminderActivity::class.java))
        }

        binding.btnAddSubtask.setOnClickListener {
            showAddSubtaskDialog()
        }

        binding.btnSave.setOnClickListener {
            val title = binding.editTitle.text.toString().trim()
            val description = binding.editDescription.text.toString().trim()
            val time = binding.editTime.text.toString().trim().ifEmpty { "08:00" }

            if (title.isBlank()) {
                Toast.makeText(this, "Vui lòng nhập tên công việc", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val userId = com.example.taskflow.data.SharedPrefsManager(this).getEffectiveUserId()
            val newTask = Task(
                userId = userId,
                title = title,
                description = description,
                date = selectedCalendar.timeInMillis,
                time = time,
                category = selectedCategory,
                priority = selectedPriority,
                status = "Chưa hoàn thành",
                isCompleted = false,
                hasReminder = binding.switchReminder.isChecked
            )
            val newId = databaseHelper.insertTask(newTask).toInt()
            if (newId <= 0) {
                Toast.makeText(this, "❌ Không thể lưu công việc vào CSDL!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            newTask.id = newId
            databaseHelper.replaceChecklistForTask(newId, subtasks)
            if (binding.switchStickyPin.isChecked) {
                com.example.taskflow.notifications.StickyTaskNotificationHelper.showStickyNotification(this, newTask)
            }
            com.example.taskflow.notifications.EventReminderScheduler.scheduleTaskReminder(this, newTask)
            TaskFlowWidgetProvider.updateAllWidgets(this)
            com.example.taskflow.data.TaskRepository.getInstance(this).refreshTasks(userId)
            Toast.makeText(this, "Đã lưu công việc!", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun setupPickers() {
        val df = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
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

        binding.boxTime.setOnClickListener {
            val hour = try { binding.editTime.text.toString().split(":")[0].toInt() } catch (_: Exception) { 8 }
            val minute = try { binding.editTime.text.toString().split(":")[1].toInt() } catch (_: Exception) { 0 }

            TimePickerDialog(
                this,
                { _, h, m ->
                    binding.editTime.setText(String.format(Locale.getDefault(), "%02d:%02d", h, m))
                },
                hour,
                minute,
                true
            ).show()
        }
    }

    private fun setupPrioritySelector() {
        fun updatePriorityUi() {
            val unselectedBg = R.drawable.bg_chip_unselected
            binding.prioHigh.setBackgroundResource(if (selectedPriority == "Cao") R.drawable.bg_priority_high_selected else unselectedBg)
            binding.prioMed.setBackgroundResource(if (selectedPriority == "Trung bình") R.drawable.bg_chip_selected else unselectedBg)
            binding.prioLow.setBackgroundResource(if (selectedPriority == "Thấp") R.drawable.bg_chip_selected else unselectedBg)

            binding.prioHigh.setTextColor(if (selectedPriority == "Cao") ContextCompat.getColor(this, R.color.priority_high_text) else ContextCompat.getColor(this, R.color.text_secondary))
            binding.prioMed.setTextColor(if (selectedPriority == "Trung bình") ContextCompat.getColor(this, R.color.primary) else ContextCompat.getColor(this, R.color.text_secondary))
            binding.prioLow.setTextColor(if (selectedPriority == "Thấp") ContextCompat.getColor(this, R.color.primary) else ContextCompat.getColor(this, R.color.text_secondary))
        }

        updatePriorityUi()

        binding.prioHigh.setOnClickListener { selectedPriority = "Cao"; updatePriorityUi() }
        binding.prioMed.setOnClickListener { selectedPriority = "Trung bình"; updatePriorityUi() }
        binding.prioLow.setOnClickListener { selectedPriority = "Thấp"; updatePriorityUi() }
    }

    private fun setupCategorySelector() {
        fun updateCatUi() {
            binding.catStudy.setBackgroundResource(if (selectedCategory == "Học tập") R.drawable.bg_chip_selected else R.drawable.bg_chip_unselected)
            binding.catWork.setBackgroundResource(if (selectedCategory == "Công việc") R.drawable.bg_chip_selected else R.drawable.bg_chip_unselected)
            binding.catPersonal.setBackgroundResource(if (selectedCategory == "Cá nhân") R.drawable.bg_chip_selected else R.drawable.bg_chip_unselected)

            val primary = ContextCompat.getColor(this, R.color.primary)
            val sec = ContextCompat.getColor(this, R.color.text_secondary)

            binding.catStudy.setTextColor(if (selectedCategory == "Học tập") primary else sec)
            binding.catWork.setTextColor(if (selectedCategory == "Công việc") primary else sec)
            binding.catPersonal.setTextColor(if (selectedCategory == "Cá nhân") primary else sec)
        }

        updateCatUi()

        binding.catStudy.setOnClickListener { selectedCategory = "Học tập"; updateCatUi() }
        binding.catWork.setOnClickListener { selectedCategory = "Công việc"; updateCatUi() }
        binding.catPersonal.setOnClickListener { selectedCategory = "Cá nhân"; updateCatUi() }
    }

    private fun renderSubtasks() {
        binding.subtaskContainer.removeAllViews()
        subtasks.forEachIndexed { index, item ->
            val row = ItemSubtaskEditBinding.inflate(layoutInflater, binding.subtaskContainer, false)
            row.tvSubtaskTitle.text = item.title

            applyStrike(row, item.isCompleted)

            row.cbSubtask.isChecked = item.isCompleted
            row.cbSubtask.setOnCheckedChangeListener { _, isChecked ->
                item.isCompleted = isChecked
                applyStrike(row, isChecked)
            }

            row.btnRemoveSubtask.setOnClickListener {
                subtasks.removeAt(index)
                renderSubtasks()
            }

            binding.subtaskContainer.addView(row.root)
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

    private fun showAddSubtaskDialog() {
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
                    subtasks.add(ChecklistItem(title = title, isCompleted = false))
                    renderSubtasks()
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
}
