package com.example.taskflow.ui

import android.app.AlertDialog
import android.os.Bundle
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.taskflow.databinding.ActivityLocationReminderBinding

class LocationReminderActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLocationReminderBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLocationReminderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBackLocation.setOnClickListener { finish() }

        binding.sliderRadius.addOnChangeListener { _, value, _ ->
            val meters = value.toInt()
            binding.tvRadiusValue.text = if (meters >= 1000) "1 km" else "$meters m"
            binding.mapIllustrated.radiusMeters = meters
        }

        binding.cardPlacePicker.setOnClickListener {
            val input = EditText(this).apply {
                setText(binding.tvPlaceName.text)
                setPadding(48, 36, 48, 36)
            }
            AlertDialog.Builder(this)
                .setTitle("Chọn địa điểm nhắc nhở")
                .setView(input)
                .setPositiveButton("Chọn") { _, _ ->
                    val name = input.text.toString().trim()
                    if (name.isNotEmpty()) {
                        binding.tvPlaceName.text = name
                        binding.mapIllustrated.placeLabel = name.take(22)
                    }
                }
                .setNegativeButton("Hủy", null)
                .show()
        }

        binding.btnSaveLocation.setOnClickListener {
            Toast.makeText(
                this,
                "Đã lưu nhắc theo địa điểm (${binding.tvRadiusValue.text})",
                Toast.LENGTH_SHORT
            ).show()
            finish()
        }
    }
}
