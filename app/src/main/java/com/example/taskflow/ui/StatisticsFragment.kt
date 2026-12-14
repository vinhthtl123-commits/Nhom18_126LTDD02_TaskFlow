package com.example.taskflow.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.taskflow.MainActivity
import com.example.taskflow.R
import com.example.taskflow.data.Task
import com.example.taskflow.databinding.FragmentStatisticsBinding
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class StatisticsFragment : Fragment() {

    private var _binding: FragmentStatisticsBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: TaskViewModel
    private lateinit var todayPlanAdapter: TodayPlanCalendarAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentStatisticsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(requireActivity())[TaskViewModel::class.java]

        todayPlanAdapter = TodayPlanCalendarAdapter(
            tasks = emptyList(),
            onTaskCheckChanged = { task, isChecked ->
                viewModel.toggleTaskComplete(task, isChecked)
            },
            onTaskClicked = { task ->
                val intent = Intent(requireContext(), TaskDetailActivity::class.java)
                intent.putExtra("TASK_ID", task.id)
                startActivity(intent)
            }
        )

        binding.rvTodayPlan.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = todayPlanAdapter
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.tasks.collect { tasks ->
                loadStatistics(tasks)
            }
        }

        binding.btnRegeneratePlan.setOnClickListener {
            viewModel.loadTasks()
            Toast.makeText(requireContext(), "✨ TaskFlow AI đã sắp xếp lại kế hoạch hôm nay theo thứ tự ưu tiên!", Toast.LENGTH_SHORT).show()
        }

        binding.btnStatsCalendar.setOnClickListener {
            (activity as? MainActivity)?.navigateToTab(R.id.nav_calendar)
        }

        binding.cardTodayPlan.setOnClickListener {
            (activity as? MainActivity)?.navigateToTab(R.id.nav_calendar)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadTasks()
    }

    private fun loadStatistics(allTasks: List<Task>) {
        val todayCal = Calendar.getInstance()
        val todayTasks = allTasks.filter { task ->
            val taskCal = Calendar.getInstance().apply { timeInMillis = task.date }
            taskCal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
            taskCal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)
        }.sortedWith(compareByDescending<Task> { it.priority == "Cao" }.thenBy { it.time })

        val total = todayTasks.size
        val completed = todayTasks.count { it.isCompleted }
        val uncompleted = total - completed
        val percent = if (total > 0) (completed * 100 / total) else 0

        binding.tvKpiTotal.text = total.toString()
        binding.tvKpiDone.text = completed.toString()
        val percentStr = String.format(Locale.getDefault(), "%d%%", percent)
        binding.tvDonutPercent.text = percentStr
        binding.tvLegendDone.text = percentStr
        binding.tvLegendPending.text = "${100 - percent}%"

        binding.donutChartTasks.setRatios(
            completed.toFloat(),
            uncompleted.toFloat(),
            0f
        )

        val monday = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            var dow = get(Calendar.DAY_OF_WEEK)
            if (dow == Calendar.SUNDAY) dow = 7 else dow -= 1
            add(Calendar.DAY_OF_MONTH, -(dow - 1))
        }

        val weekStart = monday.clone() as Calendar
        val weekEnd = monday.clone() as Calendar
        weekEnd.add(Calendar.DAY_OF_MONTH, 6)
        val df = SimpleDateFormat("dd/MM", Locale.getDefault())
        binding.tvWeeklyDateRange.text = "${df.format(weekStart.time)}–${df.format(weekEnd.time)}"

        val weeklyCounts = mutableListOf<Int>()
        for (i in 0 until 7) {
            val dayCal = monday.clone() as Calendar
            val dayCompletedCount = allTasks.count { task ->
                val taskCal = Calendar.getInstance().apply { timeInMillis = task.date }
                task.isCompleted &&
                taskCal.get(Calendar.YEAR) == dayCal.get(Calendar.YEAR) &&
                taskCal.get(Calendar.DAY_OF_YEAR) == dayCal.get(Calendar.DAY_OF_YEAR)
            }
            weeklyCounts.add(dayCompletedCount)
            monday.add(Calendar.DAY_OF_MONTH, 1)
        }
        binding.barChartWeekly.values = weeklyCounts

        todayPlanAdapter.updateTasks(todayTasks)
        if (todayTasks.isEmpty()) {
            binding.rvTodayPlan.visibility = View.GONE
            binding.tvEmptyTodayPlan.visibility = View.VISIBLE
        } else {
            binding.rvTodayPlan.visibility = View.VISIBLE
            binding.tvEmptyTodayPlan.visibility = View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

// [vinhthtl123-commits] Hoan thien bieu do thong ke tien do hoan thanh
