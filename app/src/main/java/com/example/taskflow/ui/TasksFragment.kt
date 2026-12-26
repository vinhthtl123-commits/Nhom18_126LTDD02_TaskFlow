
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
import java.util.Locale
import java.util.regex.Pattern

class TasksFragment : Fragment() {

    private var _binding: FragmentTasksBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: TaskViewModel

    private lateinit var pinnedAdapter: TaskAdapter
    private lateinit var todayAdapter: TaskAdapter
    private lateinit var tomorrowAdapter: TaskAdapter

    // Danh sách công việc gốc
    private var allTasks: List<Task> = emptyList()

    // Bộ lọc trạng thái
    // ALL: Tất cả
    // PENDING: Chưa hoàn thành
    // DONE: Đã hoàn thành
    // HIGH: Ưu tiên cao
    private var activeTab = "ALL"

    // Từ khóa tìm kiếm
    private var searchQuery = ""

    // Bộ lọc ưu tiên bổ sung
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

        // Xử lý khi đánh dấu hoàn thành công việc
        val onCheck: (Task, Boolean) -> Unit = { task, isChecked ->
            viewModel.toggleTaskComplete(task, isChecked)
        }

        // Xử lý khi nhấn vào một công việc
        val onClick: (Task) -> Unit = { task ->
            val intent = Intent(requireContext(), TaskDetailActivity::class.java)
            intent.putExtra("TASK_ID", task.id)
            startActivity(intent)
        }

        // Khởi tạo Adapter
        pinnedAdapter = TaskAdapter(
            emptyList(),
            onCheck,
            onClick,
            showCategoryOnSeparateLine = true
        )

        todayAdapter = TaskAdapter(
            emptyList(),
            onCheck,
            onClick,
            showCategoryOnSeparateLine = true
        )

        tomorrowAdapter = TaskAdapter(
            emptyList(),
            onCheck,
            onClick,
            showCategoryOnSeparateLine = true
        )

        // RecyclerView công việc được ghim
        binding.rvPinned.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = pinnedAdapter
        }

        // RecyclerView công việc hôm nay
        binding.rvToday.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = todayAdapter
        }

        // RecyclerView công việc ngày mai
        binding.rvTomorrow.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = tomorrowAdapter
        }

        // Lắng nghe dữ liệu công việc từ ViewModel
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.tasks.collect { tasks ->
                allTasks = tasks
                refreshLists()
            }
        }

        // Nút thêm công việc
        binding.btnTopAdd.setOnClickListener {
            startActivity(
                Intent(requireContext(), AddTaskActivity::class.java)
            )
        }

        // Nút mở bộ lọc
        binding.btnOpenFilter.setOnClickListener {
            FilterBottomSheet { status, priority ->

                extraPriorityFilter = priority

                activeTab = when (status) {
                    "Hoàn thành" -> "DONE"
                    "Chưa hoàn thành", "Đang làm" -> "PENDING"
                    else -> "ALL"
                }

                updateChipStyles()
                refreshLists()

            }.show(parentFragmentManager, "FilterBottomSheet")
        }

        // Tìm kiếm công việc theo từ khóa
        binding.etSearch.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(
                s: CharSequence?,
                start: Int,
                count: Int,
                after: Int
            ) {
            }

            override fun onTextChanged(
                s: CharSequence?,
                start: Int,
                before: Int,
                count: Int
            ) {
                searchQuery = s?.toString()?.trim() ?: ""
                refreshLists()
            }

            override fun afterTextChanged(s: Editable?) {
            }
        })

        // Chip tất cả
        binding.chipAll.setOnClickListener {
            activeTab = "ALL"
            extraPriorityFilter = null

            updateChipStyles()
            refreshLists()
        }

        // Chip chưa hoàn thành
        binding.chipPending.setOnClickListener {
            activeTab = "PENDING"
            extraPriorityFilter = null

            updateChipStyles()
            refreshLists()
        }

        // Chip đã hoàn thành
        binding.chipCompleted.setOnClickListener {
            activeTab = "DONE"
            extraPriorityFilter = null

            updateChipStyles()
            refreshLists()
        }

        // Chip ưu tiên cao
        binding.chipHighPriority.setOnClickListener {
            activeTab = "HIGH"
            extraPriorityFilter = "Cao"

            updateChipStyles()
            refreshLists()
        }

        updateChipStyles()
    }

    // Cập nhật giao diện các chip lọc
    private fun updateChipStyles() {

        val map = listOf(
            "ALL" to binding.chipAll,
            "PENDING" to binding.chipPending,
            "DONE" to binding.chipCompleted,
            "HIGH" to binding.chipHighPriority
        )

        map.forEach { (key, textView) ->
            styleFilterTab(textView, key == activeTab)
        }
    }

    // Thiết lập giao diện chip được chọn
    private fun styleFilterTab(
        tv: TextView,
        selected: Boolean
    ) {
        if (selected) {

            tv.setBackgroundResource(R.drawable.bg_btn_primary)
            tv.setTextColor(Color.WHITE)
            tv.typeface = Typeface.DEFAULT_BOLD

        } else {

            tv.setBackgroundResource(R.drawable.bg_chip_unselected)

            tv.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    R.color.text_secondary
                )
            )

            tv.typeface = Typeface.DEFAULT
        }
    }

    override fun onResume() {
        super.onResume()

        if (::viewModel.isInitialized) {
            viewModel.loadTasks()
        }
    }

    // Chuẩn hóa tiếng Việt:
    // "Công việc" -> "cong viec"
    // Giúp tìm kiếm không phân biệt dấu
    private fun removeDiacritics(str: String): String {

        val lowerCaseText = str.lowercase(Locale.ROOT)

        val normalizedText = Normalizer.normalize(
            lowerCaseText,
            Normalizer.Form.NFD
        )

        val pattern = Pattern.compile(
            "\\p{InCombiningDiacriticalMarks}+"
        )

        return pattern.matcher(normalizedText)
            .replaceAll("")
            .replace('đ', 'd')
    }

    // Kiểm tra từ khóa có xuất hiện trong nội dung hay không
    private fun matchesSearch(task: Task): Boolean {

        if (searchQuery.isBlank()) {
            return true
        }

        val keyword = removeDiacritics(searchQuery)

        val title = removeDiacritics(task.title)
        val category = removeDiacritics(task.category)
        val priority = removeDiacritics(task.priority)

        return title.contains(keyword) ||
                category.contains(keyword) ||
                priority.contains(keyword)
    }

    // Kiểm tra trạng thái công việc
    private fun matchesTab(task: Task): Boolean {

        return when (activeTab) {

            "PENDING" -> !task.isCompleted

            "DONE" -> task.isCompleted

            "HIGH" -> task.priority == "Cao"

            else -> true
        }
    }

    // Kiểm tra mức độ ưu tiên
    private fun matchesPriority(task: Task): Boolean {

        return extraPriorityFilter == null ||
                task.priority == extraPriorityFilter
    }

    // Làm mới danh sách công việc
    private fun refreshLists() {

        if (_binding == null) return

        // Thống kê tổng số công việc
        val doneCount = allTasks.count {
            it.isCompleted
        }

        binding.tvSummaryStats.text =
            "${allTasks.size} công việc · $doneCount đã hoàn thành"

        // Kết hợp tất cả điều kiện lọc
        val filtered = allTasks.filter { task ->

            val matchSearch = matchesSearch(task)
            val matchTab = matchesTab(task)
            val matchPriority = matchesPriority(task)

            matchSearch && matchTab && matchPriority
        }

        // Nếu đang xem công việc đã hoàn thành
        if (activeTab == "DONE") {

            binding.sectionPinned.visibility = View.GONE
            binding.sectionTomorrow.visibility = View.GONE

            binding.sectionToday.visibility =
                if (filtered.isEmpty()) View.GONE else View.VISIBLE

            binding.tvTodaySectionTitle.text = "Đã hoàn thành"
            binding.tvTodaySectionCount.text = filtered.size.toString()

            todayAdapter.updateTasks(filtered)

            // Xóa dữ liệu ở hai danh sách còn lại
            pinnedAdapter.updateTasks(emptyList())
            tomorrowAdapter.updateTasks(emptyList())

            return
        }

        binding.tvTodaySectionTitle.text = "Hôm nay"

        // Công việc được ghim
        val pinned = filtered.filter {
            it.isPinned
        }

        // Lấy ngày hôm nay và ngày mai
        val todayCal = Calendar.getInstance()

        val tomorrowCal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_MONTH, 1)
        }

        // Kiểm tra hai ngày có trùng nhau không
        val isSameDay = { millis: Long, target: Calendar ->

            val calendar = Calendar.getInstance().apply {
                timeInMillis = millis
            }

            calendar.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                    calendar.get(Calendar.DAY_OF_YEAR) ==
                    target.get(Calendar.DAY_OF_YEAR)
        }

        // Công việc không ghim và không thuộc ngày mai
        val today = filtered.filter { task ->

            !task.isPinned &&
                    (
                            isSameDay(task.date, todayCal) ||
                                    !isSameDay(task.date, tomorrowCal)
                            )
        }

        // Công việc thuộc ngày mai
        val tomorrow = filtered.filter { task ->

            !task.isPinned &&
                    isSameDay(task.date, tomorrowCal)
        }

        // Cập nhật danh sách công việc được ghim
        binding.sectionPinned.visibility =
            if (pinned.isEmpty()) View.GONE else View.VISIBLE

        binding.tvPinnedCount.text = pinned.size.toString()

        pinnedAdapter.updateTasks(pinned)

        // Cập nhật danh sách công việc hôm nay
        binding.sectionToday.visibility =
            if (today.isEmpty()) View.GONE else View.VISIBLE

        binding.tvTodaySectionCount.text = today.size.toString()

        todayAdapter.updateTasks(today)

        // Cập nhật danh sách công việc ngày mai
        binding.sectionTomorrow.visibility =
            if (tomorrow.isEmpty()) View.GONE else View.VISIBLE

        binding.tvTomorrowCount.text = tomorrow.size.toString()

        tomorrowAdapter.updateTasks(tomorrow)
    }

    override fun onDestroyView() {
        super.onDestroyView()

        _binding = null
    }
}
