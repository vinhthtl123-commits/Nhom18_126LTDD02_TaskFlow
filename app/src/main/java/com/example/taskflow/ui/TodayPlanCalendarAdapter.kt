package com.example.taskflow.ui

import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.taskflow.R
import com.example.taskflow.data.Task
import com.example.taskflow.databinding.ItemTodayPlanCalendarBinding

class TodayPlanCalendarAdapter(
    private var tasks: List<Task>,
    private val onTaskCheckChanged: (Task, Boolean) -> Unit,
    private val onTaskClicked: (Task) -> Unit
) : RecyclerView.Adapter<TodayPlanCalendarAdapter.CalendarPlanViewHolder>() {

    fun updateTasks(newTasks: List<Task>) {
        tasks = newTasks
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CalendarPlanViewHolder {
        val binding = ItemTodayPlanCalendarBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return CalendarPlanViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CalendarPlanViewHolder, position: Int) {
        holder.bind(tasks[position], position == tasks.size - 1)
    }

    override fun getItemCount(): Int = tasks.size

    inner class CalendarPlanViewHolder(private val binding: ItemTodayPlanCalendarBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(task: Task, isLastItem: Boolean) {
            val ctx = binding.root.context

            binding.tvPlanTime.text = task.time.ifBlank { "08:00" }
            binding.tvPlanTitle.text = task.title
            binding.tvPlanCategory.text = task.category.ifBlank { "Học tập" }
            binding.tvPlanPriority.text = "Ưu tiên ${task.priority}"

            // Strike through if completed
            if (task.isCompleted) {
                binding.tvPlanTitle.paintFlags = binding.tvPlanTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                binding.tvPlanTitle.setTextColor(Color.parseColor("#94A3B8"))
                binding.ivCheckStatus.setImageResource(R.drawable.ic_check_circle_teal)
                binding.viewAccentStrip.setBackgroundColor(ContextCompat.getColor(ctx, R.color.stat_green))
                binding.cardEventBox.setBackgroundColor(Color.parseColor("#F0FDF4"))
            } else {
                binding.tvPlanTitle.paintFlags = binding.tvPlanTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                binding.tvPlanTitle.setTextColor(Color.parseColor("#0F172A"))
                binding.ivCheckStatus.setImageResource(R.drawable.bg_task_checkbox)
                binding.cardEventBox.setBackgroundColor(Color.parseColor("#F8FAFC"))

                val accentColor = when (task.priority) {
                    "Cao" -> ContextCompat.getColor(ctx, R.color.priority_high_text)
                    "Trung bình" -> ContextCompat.getColor(ctx, R.color.priority_med_text)
                    else -> ContextCompat.getColor(ctx, R.color.priority_low_text)
                }
                binding.viewAccentStrip.setBackgroundColor(accentColor)
            }

            val priorityColor = when (task.priority) {
                "Cao" -> ContextCompat.getColor(ctx, R.color.priority_high_text)
                "Trung bình" -> ContextCompat.getColor(ctx, R.color.priority_med_text)
                else -> ContextCompat.getColor(ctx, R.color.priority_low_text)
            }
            binding.tvPlanPriority.setTextColor(priorityColor)

            // Timeline line visibility
            binding.viewTimelineLine.visibility = if (isLastItem) View.INVISIBLE else View.VISIBLE

            // Status toggle
            binding.ivCheckStatus.setOnClickListener {
                onTaskCheckChanged(task, !task.isCompleted)
            }

            binding.cardEventBox.setOnClickListener {
                onTaskClicked(task)
            }
        }
    }
}
