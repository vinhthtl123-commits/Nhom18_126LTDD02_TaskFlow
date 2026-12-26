package com.example.taskflow.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.taskflow.R
import com.example.taskflow.data.Task
import com.example.taskflow.databinding.FragmentTasksBinding
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Calendar
import java.util.regex.Pattern

class TasksFragment : Fragment() {

    private var _binding: FragmentTasksBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: TaskViewModel
    private lateinit var pinnedAdapter: TaskAdapter
    private lateinit var todayAdapter: TaskAdapter
    private lateinit var tomorrowAdapter: TaskAdapter

    private var allTasks: List<Task> = emptyList()
    private var activeTab = "ALL" // ALL, PENDING, DONE, HIGH
    private var searchQuery = ""
    private var extraPriorityFilter: String? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTasksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(requireActivity())[TaskViewModel::class.java]

        val onCheck: (Task, Boolean) -> Unit = { task, isChecked ->
            viewModel.toggleTaskComplete(task, isChecked)
        }
        val onClick: (Task) -> Unit = { task ->
            val intent = Intent(requireContext(), TaskDetailActivity::class.java)
            intent.putExtra("TASK_ID", task.id)
            startActivity(intent)
        }

        pinnedAdapter = TaskAdapter(emptyList(), onCheck, onClick, showCategoryOnSeparateLine = true)
        todayAdapter = TaskAdapter(emptyList(), onCheck, onClick, showCategoryOnSeparateLine = true)
        tomorrowAdapter = TaskAdapter(emptyList(), onCheck, onClick, showCategoryOnSeparateLine = true)

        binding.rvPinned.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = pinnedAdapter
        }
        binding.rvToday.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = todayAdapter
        }
        binding.rvTomorrow.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = tomorrowAdapter
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.tasks.collect { tasks ->
                allTasks = tasks
                refreshLists()
            }
        }

        binding.btnTopAdd.setOnClickListener {
            startActivity(Intent(requireContext(), AddTaskActivity::class.java))
        }

        binding.btnOpenFilter.setOnClickListener {
            FilterBottomSheet { status, prio ->
                extraPriorityFilter = prio
                activeTab = when (status) {
                    "Hoàn thành" -> "DONE"
                    "Chưa hoàn thành", "Đang làm" -> "PENDING"
                    else -> "ALL"
                }
                updateChipStyles()
                refreshLists()
            }.show(parentFragmentManager, "FilterBottomSheet")
        }

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString()?.trim() ?: ""
                refreshLists()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.chipAll.setOnClickListener { activeTab = "ALL"; extraPriorityFilter = null; updateChipStyles(); refreshLists() }
        binding.chipPending.setOnClickListener { activeTab = "PENDING"; extraPriorityFilter = null; updateChipStyles(); refreshLists() }
        binding.chipCompleted.setOnClickListener { activeTab = "DONE"; extraPriorityFilter = null; updateChipStyles(); refreshLists() }
        binding.chipHighPriority.setOnClickListener { activeTab = "HIGH"; extraPriorityFilter = "Cao"; updateChipStyles(); refreshLists() }
    }

    private fun updateChipStyles() {
        val map = listOf(
            "ALL" to binding.chipAll,
            "PENDING" to binding.chipPending,
            "DONE" to binding.chipCompleted,
            "HIGH" to binding.chipHighPriority
        )
        map.forEach { (key, tv) ->
            styleFilterTab(tv, key == activeTab)
        }
    }

    private fun styleFilterTab(tv: TextView, selected: Boolean) {
        if (selected) {
            tv.setBackgroundResource(R.drawable.bg_btn_primary)
            tv.setTextColor(Color.WHITE)
            tv.typeface = Typeface.DEFAULT_BOLD
        } else {
            tv.setBackgroundResource(R.drawable.bg_chip_unselected)
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            tv.typeface = Typeface.DEFAULT
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadTasks()
    }

    private fun removeDiacritics(str: String): String {
        val nfd = Normalizer.normalize(str, Normalizer.Form.NFD)
        val pattern = Pattern.compile("\\p{InCombiningDiacriticalMarks}+")
        return pattern.matcher(nfd).replaceAll("").replace('đ', 'd').replace('Đ', 'D')
    }

    private fun refreshLists() {
        val doneCount = allTasks.count { it.isCompleted }
        binding.tvSummaryStats.text = "${allTasks.size} công việc · $doneCount đã hoàn thành"

        // SV02 - Nguyễn Đức Vinh: tìm/lọc theo từ khóa hoặc mức ưu tiên
        val normalizedQuery = removeDiacritics(searchQuery)
        val filtered = allTasks.filter { task ->
            // Tìm trong tên, mô tả, loại và mức ưu tiên, không phân biệt dấu và hoa/thường
            val matchQuery = listOf(task.title, task.description, task.category, task.priority)
                .any { removeDiacritics(it).contains(normalizedQuery, ignoreCase = true) }
            val matchTab = when (activeTab) {
                "PENDING" -> !task.isCompleted
                "DONE" -> task.isCompleted
                "HIGH" -> task.priority == "Cao"
                else -> true
            }
            val matchPrio = extraPriorityFilter == null || task.priority == extraPriorityFilter
            // Phải thỏa cả từ khóa, tab và mức ưu tiên
            matchQuery && matchTab && matchPrio
        }

        // Đang tìm hoặc lọc thì hiện số kết quả
        if (searchQuery.isNotEmpty() || activeTab != "ALL" || extraPriorityFilter != null) {
            binding.tvSummaryStats.text = "Tìm thấy ${filtered.size} công việc"
        }

        if (activeTab == "DONE") {
            binding.sectionPinned.visibility = View.GONE
            binding.sectionTomorrow.visibility = View.GONE
            binding.sectionToday.visibility = View.VISIBLE
            binding.tvTodaySectionTitle.text = "Đã hoàn thành"
            binding.tvTodaySectionCount.text = filtered.size.toString()
            todayAdapter.updateTasks(filtered)
            return
        }

        binding.tvTodaySectionTitle.text = "Hôm nay"
        val pinned = filtered.filter { it.isPinned }

        val todayCal = Calendar.getInstance()
        val tomorrowCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 1) }

        val isSameDay = { millis: Long, target: Calendar ->
            val c = Calendar.getInstance().apply { timeInMillis = millis }
            c.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            c.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
        }

        val today = filtered.filter { !it.isPinned && (isSameDay(it.date, todayCal) || !isSameDay(it.date, tomorrowCal)) }
        val tomorrow = filtered.filter { !it.isPinned && isSameDay(it.date, tomorrowCal) }

        binding.sectionPinned.visibility = if (pinned.isEmpty()) View.GONE else View.VISIBLE
        binding.tvPinnedCount.text = pinned.size.toString()
        pinnedAdapter.updateTasks(pinned)

        binding.sectionToday.visibility = if (today.isEmpty()) View.GONE else View.VISIBLE
        binding.tvTodaySectionCount.text = today.size.toString()
        todayAdapter.updateTasks(today)

        binding.sectionTomorrow.visibility = if (tomorrow.isEmpty()) View.GONE else View.VISIBLE
        binding.tvTomorrowCount.text = tomorrow.size.toString()
        tomorrowAdapter.updateTasks(tomorrow)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
