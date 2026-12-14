package com.example.taskflow.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.taskflow.R
import com.example.taskflow.data.AiVoiceSpeaker
import com.example.taskflow.data.GeminiTaskParser
import com.example.taskflow.data.ParsedAiTask
import com.example.taskflow.data.SharedPrefsManager
import com.example.taskflow.data.Task
import com.example.taskflow.data.TaskDatabaseHelper
import com.example.taskflow.data.TaskRepository
import com.example.taskflow.databinding.ActivityAiQuickAddBinding
import com.example.taskflow.notifications.EventReminderScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AiQuickAddActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAiQuickAddBinding
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var parsedTasks: List<ParsedAiTask> = emptyList()
    private var analyzeJob: Job? = null
    private var voiceSpeaker: AiVoiceSpeaker? = null
    private var lastReplyText: String = ""

    private val micPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startVoiceRecognition()
            } else {
                Toast.makeText(this, "Cần quyền Micro để ghi âm giọng nói!", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAiQuickAddBinding.inflate(layoutInflater)
        setContentView(binding.root)
        voiceSpeaker = AiVoiceSpeaker(this)

        val content = binding.sheetContent
        content.btnCloseAi.setOnClickListener { finish() }
        content.btnReplayAiVoice.setOnClickListener {
            if (lastReplyText.isNotBlank()) {
                voiceSpeaker?.speak(lastReplyText)
            }
        }

        content.btnVoiceMic.setOnClickListener {
            if (isListening) {
                stopVoiceRecognition()
            } else if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
            ) {
                startVoiceRecognition()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        content.etAiPrompt.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val text = s?.toString()?.trim() ?: ""
                if (text.isNotBlank() && !text.startsWith("Nói hoặc gõ:")) {
                    analyzeWithDebounce(text)
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        content.btnAiEdit.setOnClickListener {
            val first = parsedTasks.firstOrNull()
            val intent = Intent(this, AddTaskActivity::class.java).apply {
                putExtra("PREFILL_TITLE", first?.title ?: content.tvParsedTitle.text.toString())
                putExtra("PREFILL_TIME", first?.time ?: content.tvParsedTime.text.toString())
                putExtra("PREFILL_PRIORITY", first?.priority ?: content.tvParsedPriority.text.toString())
                putExtra("PREFILL_CATEGORY", first?.category ?: content.tvParsedCategory.text.toString())
            }
            startActivity(intent)
            finish()
        }

        content.btnAiConfirm.setOnClickListener {
            saveParsedTasks()
        }
    }

    private fun startVoiceRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Thiết bị không hỗ trợ nhận diện giọng nói!", Toast.LENGTH_SHORT).show()
            return
        }
        val content = binding.sheetContent
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    content.btnVoiceMic.alpha = 0.65f
                    content.etAiPrompt.setText("")
                    content.etAiPrompt.hint = "🎙️ Đang nghe tiếng Việt..."
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isListening = false
                    content.btnVoiceMic.alpha = 1.0f
                }
                override fun onError(error: Int) {
                    isListening = false
                    content.btnVoiceMic.alpha = 1.0f
                    Toast.makeText(this@AiQuickAddActivity, "Không nghe rõ, hãy thử nói lại!", Toast.LENGTH_SHORT).show()
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    content.btnVoiceMic.alpha = 1.0f
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim() ?: ""
                    if (spoken.isNotBlank()) {
                        content.etAiPrompt.setText(spoken)
                        analyzePromptNow(spoken)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!partial.isNullOrBlank()) {
                        content.etAiPrompt.setText(partial)
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        speechRecognizer?.startListening(intent)
    }

    private fun stopVoiceRecognition() {
        isListening = false
        binding.sheetContent.btnVoiceMic.alpha = 1.0f
        speechRecognizer?.stopListening()
    }

    private fun analyzeWithDebounce(text: String) {
        analyzeJob?.cancel()
        analyzeJob = lifecycleScope.launch {
            delay(550)
            analyzePromptNow(text)
        }
    }

    private fun analyzePromptNow(raw: String) {
        val clean = raw.removePrefix("Nói hoặc gõ:").trim()
        if (clean.isBlank()) return
        val content = binding.sheetContent

        lifecycleScope.launch {
            content.pbAiAnalyzing.visibility = View.VISIBLE
            content.tvAiAnalyzeStatus.text = "⏳ Đang phân tích bằng Gemini AI..."
            content.tvAiAnalyzeStatus.setTextColor(ContextCompat.getColor(this@AiQuickAddActivity, R.color.primary))

            val db = TaskDatabaseHelper(this@AiQuickAddActivity)
            val prefs = SharedPrefsManager(this@AiQuickAddActivity)
            val userId = prefs.getLoggedInUserEmail().ifBlank { "default_user" }
            val result = GeminiTaskParser.parseTasks(clean, db.getAllTasks(userId), prefs.isAiRoastMode())

            content.pbAiAnalyzing.visibility = View.GONE
            content.tvAiAnalyzeStatus.text = if (result.usedGeminiApi) "✨ Gemini AI" else "✓ Đã phân tích"
            content.tvAiAnalyzeStatus.setTextColor(Color.parseColor("#0D9488"))

            if (result.replyText.isNotBlank()) {
                lastReplyText = result.replyText
                content.layoutAiReplyBubble.visibility = View.VISIBLE
                content.tvAiReplyBubble.text = "💬 ${result.replyText}"
                voiceSpeaker?.speak(result.replyText)
            }

            if (result.action == "CHAT") {
                parsedTasks = emptyList()
                content.tvParsedTitle.text = "(Chỉ trò chuyện / hỏi lịch)"
                content.tvParsedTime.text = "--:--"
                return@launch
            }

            parsedTasks = result.tasks
            val first = parsedTasks.firstOrNull() ?: return@launch
            content.tvParsedTitle.text = if (parsedTasks.size > 1) {
                "${first.title} (+${parsedTasks.size - 1} việc khác)"
            } else {
                first.title
            }
            content.tvParsedTime.text = "${first.time} · ${first.dateStr}"
            content.tvParsedPriority.text = first.priority
            content.tvParsedCategory.text = first.category

            val colorRes = when (first.priority) {
                "Cao" -> R.color.priority_high_text
                "Trung bình" -> R.color.priority_med_text
                else -> R.color.priority_low_text
            }
            content.tvParsedPriority.setTextColor(ContextCompat.getColor(this@AiQuickAddActivity, colorRes))

            if (result.message.isNotBlank()) {
                Toast.makeText(this@AiQuickAddActivity, result.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun saveParsedTasks() {
        val db = TaskDatabaseHelper(this)
        val userId = SharedPrefsManager(this).getEffectiveUserId()
        val toSave = if (parsedTasks.isNotEmpty()) {
            parsedTasks
        } else {
            listOf(GeminiTaskParser.fallbackLocalParse(binding.sheetContent.etAiPrompt.text.toString()))
        }

        var savedCount = 0
        for (item in toSave) {
            val task = Task(
                userId = userId,
                title = item.title,
                description = item.aiNote.ifBlank { "Được tạo nhanh bằng TaskFlow AI" },
                date = item.dateMillis,
                time = item.time,
                priority = item.priority,
                category = item.category,
                status = "Chưa hoàn thành",
                isCompleted = false,
                hasReminder = true,
                reminderMinutes = item.reminderMinutesBefore
            )
            val newId = db.insertTask(task).toInt()
            if (newId > 0) {
                task.id = newId
                savedCount++
                EventReminderScheduler.scheduleTaskReminder(this, task)
            }
        }
        if (savedCount == 0) {
            Toast.makeText(this, "❌ Lỗi lưu công việc vào CSDL!", Toast.LENGTH_LONG).show()
            return
        }
        TaskRepository.getInstance(this).refreshTasks(userId)
        TaskFlowWidgetProvider.updateAllWidgets(this)
        Toast.makeText(this, "✅ Đã lưu & tự sắp xếp $savedCount công việc!", Toast.LENGTH_SHORT).show()
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        analyzeJob?.cancel()
        speechRecognizer?.destroy()
        voiceSpeaker?.shutdown()
    }
}
