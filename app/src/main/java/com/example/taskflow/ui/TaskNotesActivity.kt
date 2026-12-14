package com.example.taskflow.ui

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.PopupMenu
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.taskflow.R
import com.example.taskflow.data.Task
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.databinding.ActivityTaskNotesBinding

class TaskNotesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTaskNotesBinding
    private lateinit var dbHelper: TaskDatabaseHelper
    private var currentTask: Task? = null
    private var fileCount = 4

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTaskNotesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = TaskDatabaseHelper(this)
        val taskId = intent.getIntExtra("TASK_ID", -1)
        currentTask = if (taskId != -1) dbHelper.getTaskById(taskId) else dbHelper.getAllTasks().firstOrNull()

        currentTask?.let { task ->
            binding.tvTaskTitle.text = task.title
            binding.tvCategoryGroup.text = "${task.category} · Nhóm 18"
            if (task.note.isNotBlank()) {
                binding.etTaskNote.setText(task.note)
            }
        }

        binding.btnBack.setOnClickListener { finish() }

        binding.tabDetail.setOnClickListener { finish() }

        binding.tabNotes.setOnClickListener {
            binding.tabNotes.setBackgroundResource(R.drawable.bg_segmented_selected)
            binding.tabNotes.setTextColor(ContextCompat.getColor(this, R.color.primary))
            binding.tabAttachments.setBackgroundResource(0)
            binding.tabAttachments.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            binding.scrollNotes.smoothScrollTo(0, 0)
        }

        binding.tabAttachments.setOnClickListener {
            binding.tabAttachments.setBackgroundResource(R.drawable.bg_segmented_selected)
            binding.tabAttachments.setTextColor(ContextCompat.getColor(this, R.color.primary))
            binding.tabNotes.setBackgroundResource(0)
            binding.tabNotes.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            binding.scrollNotes.post {
                binding.scrollNotes.smoothScrollTo(0, binding.sectionAttachmentsHeader.top)
            }
        }

        binding.etTaskNote.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentTask?.let { task ->
                    task.note = s?.toString() ?: ""
                    dbHelper.updateTask(task)
                    binding.tvSavedBadge.text = "Đã lưu"
                    binding.tvUpdatedStatus.text = "Vừa cập nhật"
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnAddAttachment.setOnClickListener {
            fileCount++
            binding.tvAttachmentCount.text = "$fileCount tệp"
            Toast.makeText(this, "Đã đính kèm tệp mới vào ghi chú", Toast.LENGTH_SHORT).show()
        }

        binding.btnMoreOptions.setOnClickListener { anchor ->
            val popup = PopupMenu(this, anchor)
            popup.menu.add(0, 1, 0, "Nhắc theo địa điểm")
            popup.menu.add(0, 2, 1, "Xem Thông báo & Widget")
            popup.menu.add(0, 3, 2, "Chỉnh sửa công việc")
            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> startActivity(Intent(this, LocationReminderActivity::class.java))
                    2 -> startActivity(Intent(this, WidgetPreviewActivity::class.java))
                    3 -> {
                        val editIntent = Intent(this, EditTaskActivity::class.java)
                        editIntent.putExtra("TASK_ID", currentTask?.id ?: -1)
                        startActivity(editIntent)
                    }
                }
                true
            }
            popup.show()
        }
    }
}
