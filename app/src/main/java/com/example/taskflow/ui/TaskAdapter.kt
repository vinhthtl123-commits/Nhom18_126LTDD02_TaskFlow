package com.example.taskflow.ui

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.taskflow.R
import com.example.taskflow.data.Task
import com.example.taskflow.databinding.ItemTaskBinding

class TaskAdapter(
    private var tasks: List<Task>,
    private val onTaskCheckChanged: (Task, Boolean) -> Unit,
    private val onTaskClicked: (Task) -> Unit,
    private val showCategoryOnSeparateLine: Boolean = false,
    private val showDotInPriority: Boolean = false
) : RecyclerView.Adapter<TaskAdapter.TaskViewHolder>() {

    inner class TaskViewHolder(private val binding: ItemTaskBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(task: Task) {
            val ctx = binding.root.context
            binding.textTitle.text = task.title
            binding.textTime.text = task.time

            if (task.isCompleted) {
                binding.textTitle.paintFlags = binding.textTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                binding.textTitle.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                binding.textTitle.alpha = 0.6f
                binding.textTime.alpha = 0.6f
            } else {
                binding.textTitle.paintFlags = binding.textTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                binding.textTitle.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                binding.textTitle.alpha = 1.0f
                binding.textTime.alpha = 1.0f
            }

            // Card border & checkbox style for pinned / active task
            val isHighlighted = task.isPinned && !task.isCompleted
            binding.cardRoot.setBackgroundResource(
                if (isHighlighted) R.drawable.bg_card_pinned else R.drawable.bg_card_rounded
            )
            binding.checkboxCompleted.setBackgroundResource(
                if (isHighlighted) R.drawable.bg_task_checkbox_pinned else R.drawable.bg_task_checkbox
            )

            // Subtitle vs inline category
            if (isHighlighted) {
                binding.rowSubtitle.visibility = View.VISIBLE
                binding.ivPin.visibility = if (showDotInPriority) View.GONE else View.VISIBLE
                binding.textSubtitle.text = if (showDotInPriority) {
                    "${task.category} · ${task.status} · Đã ghim"
                } else {
                    "${task.category}  •  ${task.status}"
                }
                binding.tvCategoryInline.visibility = View.GONE
                binding.tvRemainingBadge.visibility = if (showDotInPriority) View.GONE else View.VISIBLE
                binding.tvRemainingBadge.text = "Còn 2h 15m"
            } else if (showCategoryOnSeparateLine) {
                binding.rowSubtitle.visibility = View.VISIBLE
                binding.ivPin.visibility = View.GONE
                binding.textSubtitle.text = task.category
                binding.tvCategoryInline.visibility = View.GONE
                binding.tvRemainingBadge.visibility = View.GONE
            } else if (showDotInPriority) {
                binding.rowSubtitle.visibility = View.GONE
                binding.tvCategoryInline.visibility = View.GONE
                binding.tvRemainingBadge.visibility = View.GONE
            } else {
                binding.rowSubtitle.visibility = View.GONE
                binding.tvCategoryInline.visibility = View.VISIBLE
                binding.tvCategoryInline.text = "· ${task.category}"
                binding.tvRemainingBadge.visibility = View.GONE
            }

            // Priority pill styling
            val prefix = if (showDotInPriority) "● " else ""
            when (task.priority) {
                "Cao" -> {
                    binding.tvPriorityBadge.text = "${prefix}Cao"
                    binding.tvPriorityBadge.setBackgroundResource(R.drawable.bg_pill_high)
                    binding.tvPriorityBadge.setTextColor(ContextCompat.getColor(ctx, R.color.priority_high_text))
                }
                "Trung bình" -> {
                    binding.tvPriorityBadge.text = "${prefix}Trung bình"
                    binding.tvPriorityBadge.setBackgroundResource(R.drawable.bg_pill_med)
                    binding.tvPriorityBadge.setTextColor(ContextCompat.getColor(ctx, R.color.priority_med_text))
                }
                else -> {
                    binding.tvPriorityBadge.text = "${prefix}Thấp"
                    binding.tvPriorityBadge.setBackgroundResource(R.drawable.bg_pill_low)
                    binding.tvPriorityBadge.setTextColor(ContextCompat.getColor(ctx, R.color.priority_low_text))
                }
            }

            binding.checkboxCompleted.setOnCheckedChangeListener(null)
            binding.checkboxCompleted.isChecked = task.isCompleted
            binding.checkboxCompleted.setOnCheckedChangeListener { _, isChecked ->
                if (task.isCompleted != isChecked) {
                    task.isCompleted = isChecked
                    if (isChecked) {
                        binding.textTitle.paintFlags = binding.textTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                        binding.textTitle.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                        binding.textTitle.alpha = 0.6f
                        binding.textTime.alpha = 0.6f
                    } else {
                        binding.textTitle.paintFlags = binding.textTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                        binding.textTitle.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                        binding.textTitle.alpha = 1.0f
                        binding.textTime.alpha = 1.0f
                    }
                    onTaskCheckChanged(task, isChecked)
                }
            }

            binding.root.setOnClickListener {
                onTaskClicked(task)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val binding = ItemTaskBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TaskViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        holder.bind(tasks[position])
    }

    override fun getItemCount() = tasks.size

    fun updateTasks(newTasks: List<Task>) {
        tasks = newTasks
        notifyDataSetChanged()
    }
}
