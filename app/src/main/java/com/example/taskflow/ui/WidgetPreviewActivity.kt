package com.example.taskflow.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.taskflow.databinding.ActivityWidgetPreviewBinding

class WidgetPreviewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWidgetPreviewBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWidgetPreviewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnClosePreview.setOnClickListener { finish() }
        binding.iconLaunchTaskFlow.setOnClickListener { finish() }

        binding.btnNotifComplete.setOnClickListener {
            Toast.makeText(this, "Đã đánh dấu hoàn thành từ thông báo!", Toast.LENGTH_SHORT).show()
            finish()
        }

        binding.btnWidgetAddQuick.setOnClickListener {
            startActivity(Intent(this, AddTaskActivity::class.java))
        }
    }
}
