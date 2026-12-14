package com.example.taskflow.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.taskflow.R
import com.example.taskflow.data.Task
import com.example.taskflow.databinding.FragmentCalendarBinding
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class CalendarFragment : Fragment() {

    private var _binding: FragmentCalendarBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: TaskViewModel
    private lateinit var taskAdapter: TaskAdapter
    private var allTasksList: List<Task> = emptyList()

    private val calendarInstance = Calendar.getInstance()
    private var isMonthMode = true // true = Month view, false = Week view

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCalendarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(requireActivity())[TaskViewModel::class.java]

        taskAdapter = TaskAdapter(
            tasks = emptyList(),
            onTaskCheckChanged = { task, isChecked ->
                viewModel.toggleTaskComplete(task, isChecked)
            },
            onTaskClicked = { task ->
                val intent = Intent(requireContext(), TaskDetailActivity::class.java)
                intent.putExtra("TASK_ID", task.id)
                startActivity(intent)
            },
            showDotInPriority = true
        )

        binding.rvCalendarTasks.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = taskAdapter
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.tasks.collect { tasks ->
                allTasksList = tasks
                renderCalendar()
            }
        }

        binding.btnPrevMonth.setOnClickListener {
            if (isMonthMode) {
                calendarInstance.add(Calendar.MONTH, -1)
            } else {
                calendarInstance.add(Calendar.WEEK_OF_YEAR, -1)
            }
            renderCalendar()
        }

        binding.btnNextMonth.setOnClickListener {
            if (isMonthMode) {
                calendarInstance.add(Calendar.MONTH, 1)
            } else {
                calendarInstance.add(Calendar.WEEK_OF_YEAR, 1)
            }
            renderCalendar()
        }

        binding.tabWeek.setOnClickListener {
            isMonthMode = false
            binding.tabWeek.setBackgroundResource(R.drawable.bg_segmented_selected)
            binding.tabWeek.setTextColor(ContextCompat.getColor(requireContext(), R.color.primary))
            binding.tabMonth.setBackgroundColor(Color.TRANSPARENT)
            binding.tabMonth.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            renderCalendar()
        }

        binding.tabMonth.setOnClickListener {
            isMonthMode = true
            binding.tabMonth.setBackgroundResource(R.drawable.bg_segmented_selected)
            binding.tabMonth.setTextColor(ContextCompat.getColor(requireContext(), R.color.primary))
            binding.tabWeek.setBackgroundColor(Color.TRANSPARENT)
            binding.tabWeek.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            renderCalendar()
        }

        binding.btnAddFromCalendar.setOnClickListener {
            val intent = Intent(requireContext(), AddTaskActivity::class.java)
            intent.putExtra("PREFILL_DATE", calendarInstance.timeInMillis)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadTasks()
    }

    private fun renderCalendar() {
        val ctx = requireContext()
        val d = resources.displayMetrics.density

        val monthYearFormat = SimpleDateFormat("MMMM yyyy", Locale("vi", "VN"))
        if (isMonthMode) {
            binding.tvMonthYear.text = monthYearFormat.format(calendarInstance.time).replaceFirstChar { it.uppercase() }
        } else {
            val weekStart = calendarInstance.clone() as Calendar
            weekStart.firstDayOfWeek = Calendar.MONDAY
            var dow = weekStart.get(Calendar.DAY_OF_WEEK)
            if (dow == Calendar.SUNDAY) dow = 7 else dow -= 1
            weekStart.add(Calendar.DAY_OF_MONTH, -(dow - 1))

            val weekEnd = weekStart.clone() as Calendar
            weekEnd.add(Calendar.DAY_OF_MONTH, 6)
            val df = SimpleDateFormat("dd/MM", Locale.getDefault())
            binding.tvMonthYear.text = "Tuần: ${df.format(weekStart.time)} - ${df.format(weekEnd.time)}"
        }

        val container = binding.calendarGridRows
        container.removeAllViews()

        if (isMonthMode) {
            renderMonthGrid(ctx, d)
        } else {
            renderWeekGrid(ctx, d)
        }

        updateSelectedDayTasks()
    }

    private fun renderMonthGrid(ctx: android.content.Context, d: Float) {
        val tempCal = calendarInstance.clone() as Calendar
        tempCal.set(Calendar.DAY_OF_MONTH, 1)

        val maxDays = tempCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        var startDayOfWeek = tempCal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY
        if (startDayOfWeek < 0) startDayOfWeek += 7

        val container = binding.calendarGridRows
        val totalCells = startDayOfWeek + maxDays
        val rows = (totalCells + 6) / 7

        var dayCounter = 1 - startDayOfWeek
        for (r in 0 until rows) {
            val rowLayout = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (44 * d).toInt())
            }

            for (c in 0 until 7) {
                if (dayCounter in 1..maxDays) {
                    val cellDay = dayCounter
                    val cellCal = calendarInstance.clone() as Calendar
                    cellCal.set(Calendar.DAY_OF_MONTH, cellDay)

                    val isSelected = isSameDay(cellCal, calendarInstance)
                    val isToday = isSameDay(cellCal, Calendar.getInstance())

                    val cellBox = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        setBackgroundResource(
                            when {
                                isSelected -> R.drawable.bg_chip_selected
                                else -> android.R.color.transparent
                            }
                        )
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                        setOnClickListener {
                            calendarInstance.timeInMillis = cellCal.timeInMillis
                            renderCalendar()
                        }
                    }

                    val tv = TextView(ctx).apply {
                        text = cellDay.toString()
                        textSize = 14f
                        gravity = Gravity.CENTER
                        setTextColor(
                            when {
                                isSelected -> ContextCompat.getColor(ctx, R.color.primary)
                                isToday -> ContextCompat.getColor(ctx, R.color.primary)
                                else -> Color.parseColor("#0F172A")
                            }
                        )
                        if (isSelected || isToday) typeface = Typeface.DEFAULT_BOLD
                    }
                    cellBox.addView(tv)

                    val hasTask = allTasksList.any { isSameDay(Calendar.getInstance().apply { timeInMillis = it.date }, cellCal) }
                    if (hasTask) {
                        val dot = View(ctx).apply {
                            layoutParams = LinearLayout.LayoutParams((4 * d).toInt(), (4 * d).toInt()).apply {
                                setMargins(0, (2 * d).toInt(), 0, 0)
                            }
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(ContextCompat.getColor(ctx, R.color.primary))
                            }
                        }
                        cellBox.addView(dot)
                    }

                    rowLayout.addView(cellBox)
                } else {
                    val emptyBox = LinearLayout(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                    }
                    rowLayout.addView(emptyBox)
                }
                dayCounter++
            }
            container.addView(rowLayout)
        }
    }

    private fun renderWeekGrid(ctx: android.content.Context, d: Float) {
        val weekCal = calendarInstance.clone() as Calendar
        weekCal.firstDayOfWeek = Calendar.MONDAY
        var dow = weekCal.get(Calendar.DAY_OF_WEEK)
        if (dow == Calendar.SUNDAY) dow = 7 else dow -= 1
        weekCal.add(Calendar.DAY_OF_MONTH, -(dow - 1))

        val container = binding.calendarGridRows
        val rowLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (56 * d).toInt())
        }

        for (i in 0 until 7) {
            val cellCal = weekCal.clone() as Calendar
            val isSelected = isSameDay(cellCal, calendarInstance)
            val isToday = isSameDay(cellCal, Calendar.getInstance())

            val cellBox = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundResource(if (isSelected) R.drawable.bg_chip_selected else android.R.color.transparent)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener {
                    calendarInstance.timeInMillis = cellCal.timeInMillis
                    renderCalendar()
                }
            }

            val tvNum = TextView(ctx).apply {
                text = cellCal.get(Calendar.DAY_OF_MONTH).toString()
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(
                    when {
                        isSelected -> ContextCompat.getColor(ctx, R.color.primary)
                        isToday -> ContextCompat.getColor(ctx, R.color.primary)
                        else -> Color.parseColor("#0F172A")
                    }
                )
                if (isSelected || isToday) typeface = Typeface.DEFAULT_BOLD
            }
            cellBox.addView(tvNum)

            val hasTask = allTasksList.any { isSameDay(Calendar.getInstance().apply { timeInMillis = it.date }, cellCal) }
            if (hasTask) {
                val dot = View(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams((4 * d).toInt(), (4 * d).toInt()).apply {
                        setMargins(0, (3 * d).toInt(), 0, 0)
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(ContextCompat.getColor(ctx, R.color.primary))
                    }
                }
                cellBox.addView(dot)
            }

            rowLayout.addView(cellBox)
            weekCal.add(Calendar.DAY_OF_MONTH, 1)
        }
        container.addView(rowLayout)
    }

    private fun updateSelectedDayTasks() {
        val dayTasks = allTasksList.filter { isSameDay(Calendar.getInstance().apply { timeInMillis = it.date }, calendarInstance) }
        val df = SimpleDateFormat("EEEE, dd/MM", Locale("vi", "VN"))
        val dateLabel = df.format(calendarInstance.time).replaceFirstChar { it.uppercase() }

        binding.tvSelectedDateLabel.text = dateLabel
        binding.tvSelectedDateCount.text = "${dayTasks.size} công việc"
        taskAdapter.updateTasks(dayTasks)
    }

    private fun isSameDay(c1: Calendar, c2: Calendar): Boolean {
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
                c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }
}

// [vinhthtl123-commits] Cap nhat giao dien lich bieu theo doi cong viec
