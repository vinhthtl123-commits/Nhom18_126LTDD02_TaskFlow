package com.example.taskflow.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.Toast
import java.util.Locale

class AiVoiceSpeaker(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = TextToSpeech(appContext, this)
    private var isReady = false
    private var pendingText: String? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale("vi", "VN"))
            val viSupported = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
            if (!viSupported) {
                Log.w("AiVoiceSpeaker", "Vietnamese TTS not supported (code=$res), falling back to default locale")
                tts?.setLanguage(Locale.getDefault())
                showToast("Máy chưa có gói giọng tiếng Việt, đang dùng giọng mặc định!")
            }
            isReady = true
            tts?.setSpeechRate(1.05f)
            pendingText?.let {
                speakNow(it)
                pendingText = null
            }
        } else {
            Log.e("AiVoiceSpeaker", "TTS initialization failed with status=$status")
            showToast("Không thể khởi tạo giọng nói (TTS) trên thiết bị này.")
        }
    }

    private fun showToast(msg: String) {
        mainHandler.post {
            Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        if (!SharedPrefsManager(appContext).isAiTtsEnabled()) return
        if (isReady) {
            speakNow(text)
        } else {
            pendingText = text
        }
    }

    private fun speakNow(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "taskflow_ai_tts_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
