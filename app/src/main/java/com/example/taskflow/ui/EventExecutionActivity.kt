package com.example.taskflow.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.databinding.ActivityEventExecutionBinding
import java.util.Locale
import java.util.concurrent.Future

class EventExecutionActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEventExecutionBinding
    private lateinit var dbHelper: TaskDatabaseHelper
    private lateinit var prefsManager: SharedPrefsManager
    private var isExecuting = false
    private var timerSeconds = 0
    private var eventPoints = 15
    private val handler = Handler(Looper.getMainLooper())
    private var timerRunnable: Runnable? = null

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                startFrontCamera()
            } else {
                Toast.makeText(this, "Cần cấp quyền Camera để thực hiện sự kiện!", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEventExecutionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = TaskDatabaseHelper(this)
        prefsManager = SharedPrefsManager(this)

        val eventTitle = intent.getStringExtra("EVENT_TITLE") ?: "🏋️ Hít đất 15 cái"
        eventPoints = intent.getIntExtra("EVENT_POINTS", 15)
        binding.tvEventName.text = "$eventTitle (+$eventPoints điểm)"

        binding.btnBack.setOnClickListener { finish() }

        checkCameraPermission()

        binding.btnStartExecution.setOnClickListener {
            if (!isExecuting) {
                startExecutionSession()
            } else {
                Toast.makeText(this, "Đang trong quá trình thực hiện!", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnCompleteExecution.setOnClickListener {
            if (!isExecuting && timerSeconds == 0) {
                Toast.makeText(this, "Hãy bấm 'Bắt đầu thực hiện' trước khi hoàn thành!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            stopTimer()
            val email = prefsManager.getLoggedInUserEmail().ifBlank { "vu@taskflow.com" }
            dbHelper.recordEventSubmission(email, eventTitle, timerSeconds, eventPoints)
            val monthlyPts = dbHelper.getUserMonthlyPoints(email)

            AlertDialog.Builder(this)
                .setTitle("Hoàn thành sự kiện 🎯")
                .setMessage("Chúc mừng bạn đã hoàn thành \"$eventTitle\"!\n\n⭐ Bạn được cộng +$eventPoints điểm.\n🏆 Tổng điểm tháng này: $monthlyPts điểm.")
                .setPositiveButton("Tuyệt vời") { _, _ ->
                    finish()
                }
                .setCancelable(false)
                .show()
        }
    }

    private fun checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startFrontCamera()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startFrontCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = (cameraProviderFuture as Future<*>).get() as ProcessCameraProvider
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(binding.previewViewCamera.surfaceProvider)
                val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, cameraSelector, preview)
                binding.tvCameraStatus.text = "📷 Camera trước sẵn sàng"
            } catch (e: Exception) {
                binding.tvCameraStatus.text = "📷 Camera mô phỏng (Thiết bị/Emulator)"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun startExecutionSession() {
        isExecuting = true
        binding.tvCameraStatus.text = "🔴 Đang ghi hình camera trước..."
        binding.btnStartExecution.text = "▶️ Đang thực hiện..."
        binding.btnStartExecution.isEnabled = false

        timerRunnable = object : Runnable {
            override fun run() {
                timerSeconds++
                val m = timerSeconds / 60
                val s = timerSeconds % 60
                binding.tvExecutionTimer.text = String.format(Locale.getDefault(), "%02d:%02d", m, s)
                handler.postDelayed(this, 1000L)
            }
        }
        handler.post(timerRunnable!!)
    }

    private fun stopTimer() {
        timerRunnable?.let { handler.removeCallbacks(it) }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopTimer()
    }
}
