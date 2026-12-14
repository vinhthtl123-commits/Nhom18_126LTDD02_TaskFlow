package com.example.taskflow.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.Editable
import android.text.TextWatcher
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import java.io.ByteArrayOutputStream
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
import com.example.taskflow.databinding.BottomSheetAiQuickAddBinding
import com.example.taskflow.notifications.EventReminderScheduler
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AiQuickAddBottomSheet(
    private val onTaskCreated: (() -> Unit)? = null
) : BottomSheetDialogFragment() {

    private var _binding: BottomSheetAiQuickAddBinding? = null
    private val binding get() = _binding!!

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
                Toast.makeText(requireContext(), "Cần quyền Micro để ghi âm giọng nói!", Toast.LENGTH_SHORT).show()
            }
        }

    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                try {
                    val inputStream = requireContext().contentResolver.openInputStream(uri)
                    val bmp = BitmapFactory.decodeStream(inputStream)
                    inputStream?.close()
                    if (bmp != null) analyzeBitmapWithAi(bmp)
                } catch (e: Exception) {
                    Toast.makeText(requireContext(), "Không đọc được ảnh: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            }
        }

    private val takePhotoLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
            if (bmp != null) {
                analyzeBitmapWithAi(bmp)
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetAiQuickAddBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        voiceSpeaker = AiVoiceSpeaker(requireContext())
        binding.btnCloseAi.setOnClickListener { dismiss() }
        binding.btnScanImage.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("📷 Quét ảnh lịch học / tin nhắn")
                .setItems(arrayOf("🖼️ Chọn ảnh từ thư viện", "📷 Chụp ảnh mới")) { _, which ->
                    if (which == 0) pickImageLauncher.launch("image/*")
                    else takePhotoLauncher.launch(null)
                }
                .show()
        }
        binding.btnReplayAiVoice.setOnClickListener {
            if (lastReplyText.isNotBlank()) {
                voiceSpeaker?.speak(lastReplyText)
            }
        }

        binding.btnVoiceMic.setOnClickListener {
            if (isListening) {
                stopVoiceRecognition()
            } else {
                if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED
                ) {
                    startVoiceRecognition()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }

        binding.etAiPrompt.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val text = s?.toString()?.trim() ?: ""
                if (text.isNotBlank() && !text.startsWith("Nói hoặc gõ:")) {
                    analyzeWithDebounce(text)
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnAiEdit.setOnClickListener {
            val first = parsedTasks.firstOrNull()
            val intent = Intent(requireContext(), AddTaskActivity::class.java).apply {
                putExtra("PREFILL_TITLE", first?.title ?: binding.tvParsedTitle.text.toString())
                putExtra("PREFILL_TIME", first?.time ?: binding.tvParsedTime.text.toString())
                putExtra("PREFILL_PRIORITY", first?.priority ?: binding.tvParsedPriority.text.toString())
                putExtra("PREFILL_CATEGORY", first?.category ?: binding.tvParsedCategory.text.toString())
            }
            startActivity(intent)
            dismiss()
        }

        binding.btnAiConfirm.setOnClickListener {
            saveParsedTasks()
        }
    }

    private fun startVoiceRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(requireContext())) {
            Toast.makeText(requireContext(), "Thiết bị không hỗ trợ nhận diện giọng nói!", Toast.LENGTH_SHORT).show()
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(requireContext()).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    binding.btnVoiceMic.alpha = 0.65f
                    binding.etAiPrompt.setText("")
                    binding.etAiPrompt.hint = "🎙️ Đang nghe tiếng Việt..."
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isListening = false
                    binding.btnVoiceMic.alpha = 1.0f
                }

                override fun onError(error: Int) {
                    isListening = false
                    binding.btnVoiceMic.alpha = 1.0f
                    Toast.makeText(requireContext(), "Không nghe rõ, hãy thử nói lại!", Toast.LENGTH_SHORT).show()
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    binding.btnVoiceMic.alpha = 1.0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val spoken = matches?.firstOrNull()?.trim() ?: ""
                    if (spoken.isNotBlank()) {
                        binding.etAiPrompt.setText(spoken)
                        analyzePromptNow(spoken)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!partial.isNullOrBlank()) {
                        binding.etAiPrompt.setText(partial)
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
        binding.btnVoiceMic.alpha = 1.0f
        speechRecognizer?.stopListening()
    }

    private fun analyzeWithDebounce(text: String) {
        analyzeJob?.cancel()
        analyzeJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(550)
            analyzePromptNow(text)
        }
    }

    private fun analyzePromptNow(raw: String) {
        val clean = raw.removePrefix("Nói hoặc gõ:").trim()
        if (clean.isBlank()) return

        viewLifecycleOwner.lifecycleScope.launch {
            binding.pbAiAnalyzing.visibility = View.VISIBLE
            binding.tvAiAnalyzeStatus.text = "⏳ Đang phân tích bằng Gemini AI..."
            binding.tvAiAnalyzeStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.primary))

            val db = TaskDatabaseHelper(requireContext())
            val prefs = SharedPrefsManager(requireContext())
            val userId = prefs.getLoggedInUserEmail().ifBlank { "default_user" }
            val existing = db.getAllTasks(userId)

            val result = GeminiTaskParser.parseTasks(clean, existing, prefs.isAiRoastMode(), prefs.getSelectedAiPersona())
            if (!isAdded || _binding == null) return@launch

            binding.pbAiAnalyzing.visibility = View.GONE
            binding.tvAiAnalyzeStatus.text = if (result.usedGeminiApi) "✨ Gemini AI" else "✓ Đã phân tích"
            binding.tvAiAnalyzeStatus.setTextColor(Color.parseColor("#0D9488"))

            if (result.replyText.isNotBlank()) {
                lastReplyText = result.replyText
                binding.layoutAiReplyBubble.visibility = View.VISIBLE
                binding.tvAiReplyBubble.text = "💬 ${result.replyText}"
                voiceSpeaker?.speak(result.replyText)
            }

            if (result.action == "CHAT") {
                parsedTasks = emptyList()
                binding.tvParsedTitle.text = "(Chỉ trò chuyện / hỏi lịch)"
                binding.tvParsedTime.text = "--:--"
                return@launch
            }

            parsedTasks = result.tasks
            val first = parsedTasks.firstOrNull() ?: return@launch

            val titleDisplay = if (parsedTasks.size > 1) {
                "${first.title} (+${parsedTasks.size - 1} việc khác)"
            } else {
                first.title
            }
            binding.tvParsedTitle.text = titleDisplay
            binding.tvParsedTime.text = "${first.time} · ${first.dateStr}"
            binding.tvParsedPriority.text = first.priority
            binding.tvParsedCategory.text = first.category

            val colorRes = when (first.priority) {
                "Cao" -> R.color.priority_high_text
                "Trung bình" -> R.color.priority_med_text
                else -> R.color.priority_low_text
            }
            binding.tvParsedPriority.setTextColor(ContextCompat.getColor(requireContext(), colorRes))

            if (result.message.isNotBlank()) {
                Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun saveParsedTasks() {
        val db = TaskDatabaseHelper(requireContext())
        val prefs = SharedPrefsManager(requireContext())
        val userId = prefs.getEffectiveUserId()

        val toSave = if (parsedTasks.isNotEmpty()) {
            parsedTasks
        } else {
            listOf(GeminiTaskParser.fallbackLocalParse(binding.etAiPrompt.text.toString()))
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
                EventReminderScheduler.scheduleTaskReminder(requireContext(), task)
            }
        }

        if (savedCount == 0) {
            Toast.makeText(requireContext(), "❌ Lỗi lưu công việc vào CSDL!", Toast.LENGTH_LONG).show()
            return
        }

        // Auto-sort refresh + update Home Widget
        TaskRepository.getInstance(requireContext()).refreshTasks(userId)
        TaskFlowWidgetProvider.updateAllWidgets(requireContext())
        Toast.makeText(requireContext(), "✅ Đã lưu & tự sắp xếp $savedCount công việc!", Toast.LENGTH_SHORT).show()
        onTaskCreated?.invoke()
        dismiss()
    }

    private fun analyzeBitmapWithAi(bitmap: Bitmap) {
        val maxDim = 1024
        val scale = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
        } else bitmap

        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 75, baos)
        val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

        viewLifecycleOwner.lifecycleScope.launch {
            binding.pbAiAnalyzing.visibility = View.VISIBLE
            binding.tvAiAnalyzeStatus.text = "⏳ AI đang đọc ảnh lịch..."
            binding.tvAiAnalyzeStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.primary))

            val db = TaskDatabaseHelper(requireContext())
            val prefs = SharedPrefsManager(requireContext())
            val userId = prefs.getEffectiveUserId()
            val result = GeminiTaskParser.parseTasksFromImageBase64(base64, db.getAllTasks(userId), prefs.getSelectedAiPersona())
            if (!isAdded || _binding == null) return@launch

            binding.pbAiAnalyzing.visibility = View.GONE
            binding.tvAiAnalyzeStatus.text = "📷 Đã quét ảnh"
            binding.tvAiAnalyzeStatus.setTextColor(Color.parseColor("#0D9488"))

            if (result.replyText.isNotBlank()) {
                lastReplyText = result.replyText
                binding.layoutAiReplyBubble.visibility = View.VISIBLE
                binding.tvAiReplyBubble.text = "💬 ${result.replyText}"
                voiceSpeaker?.speak(result.replyText)
            }

            parsedTasks = result.tasks
            val first = parsedTasks.firstOrNull() ?: return@launch
            binding.tvParsedTitle.text = if (parsedTasks.size > 1) {
                "${first.title} (+${parsedTasks.size - 1} việc từ ảnh)"
            } else first.title
            binding.tvParsedTime.text = "${first.time} · ${first.dateStr}"
            binding.tvParsedPriority.text = first.priority
            binding.tvParsedCategory.text = first.category
            if (result.message.isNotBlank()) {
                Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        analyzeJob?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
        voiceSpeaker?.shutdown()
        voiceSpeaker = null
        _binding = null
    }
}
