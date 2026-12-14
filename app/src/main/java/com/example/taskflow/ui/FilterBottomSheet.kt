package com.example.taskflow.ui

import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.taskflow.R
import com.example.taskflow.databinding.BottomSheetFilterBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class FilterBottomSheet(
    private val onApply: (status: String, priority: String?) -> Unit
) : BottomSheetDialogFragment() {

    private var _binding: BottomSheetFilterBinding? = null
    private val binding get() = _binding!!

    private var selectedStatus = "Chưa hoàn thành"
    private var selectedPriority: String? = "Cao"
    private var selectedDue = "7 ngày tới"
    private var selectedSort = "Hạn gần nhất"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetFilterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnCloseFilter.setOnClickListener { dismiss() }

        val statusMap = mapOf(
            "Tất cả" to binding.fStatusAll,
            "Chưa hoàn thành" to binding.fStatusUncompleted,
            "Đang làm" to binding.fStatusDoing,
            "Hoàn thành" to binding.fStatusDone
        )

        fun refreshStatusGroup() {
            statusMap.forEach { (label, tv) ->
                styleChip(tv, label == selectedStatus, label)
            }
        }
        statusMap.forEach { (label, tv) ->
            tv.setOnClickListener {
                selectedStatus = label
                refreshStatusGroup()
            }
        }

        val prioMap = mapOf(
            "Thấp" to Pair(binding.fPrioLow, "🟢"),
            "Trung bình" to Pair(binding.fPrioMed, "🟠"),
            "Cao" to Pair(binding.fPrioHigh, "🔴")
        )

        fun refreshPriorityGroup() {
            prioMap.forEach { (label, pair) ->
                val (tv, dot) = pair
                val active = selectedPriority == label
                tv.setBackgroundResource(if (active) R.drawable.bg_chip_selected else R.drawable.bg_chip_unselected)
                tv.setTextColor(ContextCompat.getColor(requireContext(), if (active) R.color.primary else R.color.text_primary))
                tv.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                tv.text = if (active) "$dot ✓ $label" else "$dot  $label"
            }
        }
        prioMap.forEach { (label, pair) ->
            pair.first.setOnClickListener {
                selectedPriority = if (selectedPriority == label) null else label
                refreshPriorityGroup()
            }
        }

        val dueMap = mapOf(
            "Hôm nay" to binding.fDueToday,
            "7 ngày tới" to binding.fDue7Days,
            "Tháng này" to binding.fDueMonth,
            "Tùy chọn" to binding.fDueCustom
        )
        fun refreshDueGroup() {
            dueMap.forEach { (label, tv) -> styleChip(tv, label == selectedDue, label) }
        }
        dueMap.forEach { (label, tv) ->
            tv.setOnClickListener {
                selectedDue = label
                refreshDueGroup()
            }
        }

        val sortMap = mapOf(
            "Hạn gần nhất" to binding.fSortNearest,
            "Ưu tiên cao trước" to binding.fSortPriority,
            "Mới tạo" to binding.fSortNewest
        )
        fun refreshSortGroup() {
            sortMap.forEach { (label, tv) -> styleChip(tv, label == selectedSort, label) }
        }
        sortMap.forEach { (label, tv) ->
            tv.setOnClickListener {
                selectedSort = label
                refreshSortGroup()
            }
        }

        binding.btnResetFilter.setOnClickListener {
            selectedStatus = "Tất cả"
            selectedPriority = null
            selectedDue = "7 ngày tới"
            selectedSort = "Hạn gần nhất"
            refreshStatusGroup()
            refreshPriorityGroup()
            refreshDueGroup()
            refreshSortGroup()
            onApply("Tất cả", null)
            dismiss()
        }

        binding.btnApplyFilter.setOnClickListener {
            onApply(selectedStatus, selectedPriority)
            dismiss()
        }
    }

    private fun styleChip(tv: TextView, active: Boolean, baseLabel: String) {
        tv.setBackgroundResource(if (active) R.drawable.bg_chip_selected else R.drawable.bg_chip_unselected)
        tv.setTextColor(ContextCompat.getColor(requireContext(), if (active) R.color.primary else R.color.text_primary))
        tv.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        tv.text = if (active) "✓  $baseLabel" else baseLabel
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
