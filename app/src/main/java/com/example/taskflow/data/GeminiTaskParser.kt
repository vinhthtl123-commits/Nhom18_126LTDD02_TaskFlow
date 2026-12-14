/**
 * Thành phần tích hợp REST API AI (gemini-2.5-flash) phân tích văn bản, giọng nói và quét ảnh lịch thành công việc.
 */
package com.example.taskflow.data

import android.util.Log
import com.example.taskflow.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ParsedAiTask(
    val title: String,
    val dateMillis: Long,
    val dateStr: String,
    val time: String,
    val priority: String, // "Cao", "Trung bình", "Thấp"
    val category: String, // "Học tập", "Công việc", "Cá nhân", "Khác"
    val reminderMinutesBefore: Int = 15,
    val aiNote: String = ""
)

data class GeminiParseResult(
    val action: String = "CREATE_TASK", // "CREATE_TASK" | "CHAT"
    val replyText: String = "",
    val tasks: List<ParsedAiTask> = emptyList(),
    val usedGeminiApi: Boolean = false,
    val message: String = ""
)

object GeminiTaskParser {

    suspend fun parseTasks(
        promptText: String,
        existingTasks: List<Task>,
        isRoastMode: Boolean = true,
        personaKey: String = if (isRoastMode) SharedPrefsManager.PERSONA_GANGSTER else SharedPrefsManager.PERSONA_POLITE
    ): GeminiParseResult = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank() || apiKey == "YOUR_API_KEY_HERE") {
            return@withContext fallbackLocalResult(
                promptText = promptText,
                existingTasks = existingTasks,
                isRoastMode = isRoastMode,
                usedGeminiApi = false,
                statusMsg = "Chưa cấu hình GEMINI_API_KEY trong local.properties (đang dùng phân tích cục bộ)."
            )
        }

        try {
            val nowDf = SimpleDateFormat("yyyy-MM-dd HH:mm (EEEE)", Locale("vi", "VN"))
            val currentDateTime = nowDf.format(Date())
            val pendingTasks = existingTasks.filter { !it.isCompleted }
            val existingSummary = pendingTasks.take(8).joinToString("; ") {
                "${it.title} (${it.time})"
            }.ifBlank { "Không có" }

            val personaPrompt = buildPersonaInstruction(personaKey, pendingTasks.size)

            val systemPrompt = """
                Bạn là trợ lý quản lý công việc thông minh TaskFlow AI.
                Thời gian hiện tại: $currentDateTime.
                Số công việc chưa xong hiện tại: ${pendingTasks.size}. Danh sách: $existingSummary.

                $personaPrompt

                Hãy phân tích câu nói/văn bản sau và trả về DUY NHẤT 1 JSON Object thuần (KHÔNG giải thích thêm):
                {
                  "action": "CREATE_TASK" hoặc "CHAT" (chọn "CHAT" nếu người dùng chỉ hỏi lịch, tâm sự hoặc hỏi còn bao nhiêu việc; chọn "CREATE_TASK" nếu muốn tạo việc/ghi chú mới),
                  "replyText": "Câu trả lời ngắn gọn 1-2 câu đúng theo tính cách đang bật ở trên",
                  "tasks": [
                    {
                      "title": "Tên công việc ngắn gọn",
                      "date": "YYYY-MM-DD",
                      "time": "HH:mm",
                      "priority": "HIGH" | "MEDIUM" | "LOW",
                      "category": "Học tập" | "Công việc" | "Cá nhân" | "Khác",
                      "reminderMinutesBefore": 15,
                      "aiNote": "Ghi chú ngắn gọn hoặc gợi ý khung giờ"
                    }
                  ]
                }
                (Nếu action là "CHAT", mảng "tasks" để rỗng []).

                Câu người dùng: "$promptText"
            """.trimIndent()

            val endpoints = listOf(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=$apiKey",
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
            )

            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply {
                                put("text", systemPrompt)
                            })
                        })
                    })
                })
            }

            var responseCode = -1
            var responseText = ""
            for (endpoint in endpoints) {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    connectTimeout = 15000
                    readTimeout = 20000
                    doOutput = true
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(bodyJson.toString()) }
                responseCode = conn.responseCode
                val stream = if (responseCode in 200..299) conn.inputStream else conn.errorStream
                responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                if (responseCode in 200..299) {
                    Log.d("GeminiTaskParser", "Success ($responseCode) URL=$endpoint")
                    break
                } else {
                    Log.e("GeminiTaskParser", "HTTP $responseCode | URL=$endpoint | Body=$responseText")
                }
            }

            if (responseCode !in 200..299) {
                return@withContext fallbackLocalResult(
                    promptText = promptText,
                    existingTasks = existingTasks,
                    isRoastMode = isRoastMode,
                    usedGeminiApi = false,
                    statusMsg = "Gemini API lỗi ($responseCode), đã chuyển sang phân tích cục bộ."
                )
            }

            val root = JSONObject(responseText)
            val rawText = root.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")

            val cleaned = rawText
                .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
                .replace("```", "")
                .trim()

            var action = "CREATE_TASK"
            var replyText = ""
            val parsedList = mutableListOf<ParsedAiTask>()

            if (cleaned.startsWith("[")) {
                val arr = JSONArray(cleaned)
                for (i in 0 until arr.length()) {
                    parsedList.add(jsonObjectToParsedTask(arr.getJSONObject(i)))
                }
            } else {
                val obj = JSONObject(cleaned)
                if (obj.has("action") || obj.has("tasks")) {
                    action = obj.optString("action", "CREATE_TASK").uppercase(Locale.US)
                    replyText = obj.optString("replyText", "")
                    val tasksArr = obj.optJSONArray("tasks")
                    if (tasksArr != null) {
                        for (i in 0 until tasksArr.length()) {
                            parsedList.add(jsonObjectToParsedTask(tasksArr.getJSONObject(i)))
                        }
                    }
                } else {
                    parsedList.add(jsonObjectToParsedTask(obj))
                }
            }

            if (action == "CREATE_TASK" && parsedList.isEmpty()) {
                parsedList.add(fallbackLocalParse(promptText))
            }
            if (replyText.isBlank()) {
                replyText = defaultReplyText(action, pendingTasks.size, isRoastMode)
            }

            GeminiParseResult(
                action = action,
                replyText = replyText,
                tasks = parsedList,
                usedGeminiApi = true,
                message = "✨ Gemini AI"
            )
        } catch (e: Exception) {
            Log.e("GeminiTaskParser", "Parse error: ${e.message}", e)
            fallbackLocalResult(
                promptText = promptText,
                existingTasks = existingTasks,
                isRoastMode = isRoastMode,
                usedGeminiApi = false,
                statusMsg = "Phân tích cục bộ (${e.localizedMessage ?: "Offline"})."
            )
        }
    }

    private fun fallbackLocalResult(
        promptText: String,
        existingTasks: List<Task>,
        isRoastMode: Boolean,
        usedGeminiApi: Boolean,
        statusMsg: String
    ): GeminiParseResult {
        val lower = promptText.lowercase(Locale.getDefault())
        val pendingCount = existingTasks.count { !it.isCompleted }
        val isChatOnly = lower.contains("còn mấy việc") ||
            lower.contains("có gì làm") ||
            lower.contains("lịch hôm nay") ||
            lower.contains("mấy việc") ||
            lower.startsWith("chào") ||
            lower.startsWith("hi ")

        return if (isChatOnly) {
            val reply = if (isRoastMode) {
                if (pendingCount > 0) {
                    "Còn tận $pendingCount việc lù lù ra kia kìa, định để sang năm làm luôn hay sao?"
                } else {
                    "Trống trơn chẳng còn việc nào, nhưng đừng có nằm ườn lướt TikTok cả ngày đấy!"
                }
            } else {
                if (pendingCount > 0) {
                    "Bạn hiện còn $pendingCount công việc chưa hoàn thành hôm nay."
                } else {
                    "Bạn đã hoàn thành hết công việc hiện tại rồi!"
                }
            }
            GeminiParseResult(
                action = "CHAT",
                replyText = reply,
                tasks = emptyList(),
                usedGeminiApi = usedGeminiApi,
                message = statusMsg
            )
        } else {
            val task = fallbackLocalParse(promptText)
            val reply = defaultReplyText("CREATE_TASK", pendingCount, isRoastMode)
            GeminiParseResult(
                action = "CREATE_TASK",
                replyText = reply,
                tasks = listOf(task),
                usedGeminiApi = usedGeminiApi,
                message = statusMsg
            )
        }
    }

    private fun defaultReplyText(action: String, pendingCount: Int, isRoastMode: Boolean): String {
        return if (isRoastMode) {
            if (action == "CHAT") {
                "Còn tận $pendingCount việc lù lù ra kia kìa, lo mà giải quyết đi!"
            } else {
                listOf(
                    "Ghi rồi nha, đừng có ghi cho có xong lát lại lướt TikTok quên luôn đấy.",
                    "Lại nước đến chân mới nhảy à? Thôi lưu rồi đó, lo mà làm đi kẻo toang.",
                    "Rồi xong, tui lên lịch cho rồi đó. Lần này làm cho đàng hoàng nha!"
                ).random()
            }
        } else {
            if (action == "CHAT") {
                "Bạn hiện có $pendingCount công việc chưa hoàn thành."
            } else {
                "Đã ghi nhận và sắp xếp công việc vào lịch trình của bạn."
            }
        }
    }

    private fun jsonObjectToParsedTask(obj: JSONObject): ParsedAiTask {
        val title = obj.optString("title", "Công việc mới").ifBlank { "Công việc mới" }
        val dateStr = obj.optString("date", todayDateStr())
        val timeStr = obj.optString("time", "08:00").ifBlank { "08:00" }
        val rawPriority = obj.optString("priority", "MEDIUM").uppercase(Locale.US)
        val priority = when (rawPriority) {
            "HIGH", "CAO" -> "Cao"
            "LOW", "THẤP" -> "Thấp"
            else -> "Trung bình"
        }
        val category = obj.optString("category", "Học tập").ifBlank { "Học tập" }
        val reminderMins = obj.optInt("reminderMinutesBefore", 15).coerceAtLeast(1)
        val aiNote = obj.optString("aiNote", "")
        val dateMillis = parseDateTimeMillis(dateStr, timeStr)

        return ParsedAiTask(
            title = title,
            dateMillis = dateMillis,
            dateStr = dateStr,
            time = timeStr,
            priority = priority,
            category = category,
            reminderMinutesBefore = reminderMins,
            aiNote = aiNote
        )
    }

    private fun todayDateStr(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    private fun parseDateTimeMillis(dateStr: String, timeStr: String): Long {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            sdf.parse("$dateStr $timeStr")?.time ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }

    fun fallbackLocalParse(raw: String): ParsedAiTask {
        val clean = raw.removePrefix("Nói hoặc gõ:").trim()
        val lower = clean.lowercase(Locale.getDefault())
        val priority = when {
            lower.contains("thấp") -> "Thấp"
            lower.contains("trung bình") || lower.contains("vừa") -> "Trung bình"
            else -> "Cao"
        }
        val category = when {
            lower.contains("gym") || lower.contains("mua") || lower.contains("cá nhân") -> "Cá nhân"
            lower.contains("họp") || lower.contains("công việc") || lower.contains("email") -> "Công việc"
            else -> "Học tập"
        }
        val hourRegex = Regex("(\\d{1,2})\\s*(?:h|:)(\\d{0,2})")
        val match = hourRegex.find(lower)
        val time = if (match != null) {
            val h = match.groupValues[1].padStart(2, '0')
            val m = match.groupValues[2].ifEmpty { "00" }.padStart(2, '0')
            "$h:$m"
        } else {
            "08:00"
        }

        val cal = Calendar.getInstance()
        if (lower.contains("ngày mai") || lower.contains("mai")) {
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)

        var title = clean
            .replace(Regex("(?i),?\\s*ưu tiên\\s*(cao|trung bình|thấp)"), "")
            .replace(Regex("(?i)\\s*(ngày mai|hôm nay|thứ\\s*(hai|ba|tư|năm|sáu|bảy|chủ nhật))"), "")
            .replace(hourRegex, "")
            .trim(' ', ',', '-')
        if (title.isBlank()) title = "Công việc mới"

        return ParsedAiTask(
            title = title,
            dateMillis = parseDateTimeMillis(dateStr, time),
            dateStr = dateStr,
            time = time,
            priority = priority,
            category = category,
            reminderMinutesBefore = 15,
            aiNote = "Tạo nhanh bằng TaskFlow AI"
        )
    }

    suspend fun breakdownSubtasks(
        taskTitle: String,
        taskDescription: String,
        isRoastMode: Boolean = true
    ): Pair<List<String>, String> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank() || apiKey == "YOUR_API_KEY_HERE") {
            return@withContext fallbackSubtasks(taskTitle, isRoastMode)
        }

        try {
            val tone = if (isRoastMode) {
                "Giọng điệu hơi cục súc nhưng có tâm (khịa nhẹ kiểu bạn thân)."
            } else {
                "Giọng điệu lịch sự, khích lệ."
            }
            val prompt = """
                Công việc: "$taskTitle"
                Mô tả: "$taskDescription"
                Hãy chia nhỏ công việc này thành 4 đến 5 bước nhỏ dễ làm (mỗi bước khoảng 10-15 phút).
                $tone
                Trả về DUY NHẤT 1 JSON Object:
                {
                  "replyText": "1 câu nhận xét ngắn",
                  "steps": ["Bước 1 (10p): ...", "Bước 2 (15p): ...", ...]
                }
            """.trimIndent()

            val endpoints = listOf(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=$apiKey",
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
            )

            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                        })
                    })
                })
            }

            var responseCode = -1
            var responseText = ""
            for (endpoint in endpoints) {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    connectTimeout = 12000
                    readTimeout = 15000
                    doOutput = true
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(bodyJson.toString()) }
                responseCode = conn.responseCode
                val stream = if (responseCode in 200..299) conn.inputStream else conn.errorStream
                responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                if (responseCode in 200..299) break
                Log.e("GeminiTaskParser", "Breakdown HTTP $responseCode | URL=$endpoint | Body=$responseText")
            }

            if (responseCode !in 200..299) {
                return@withContext fallbackSubtasks(taskTitle, isRoastMode)
            }

            val rawText = JSONObject(responseText)
                .getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts")
                .getJSONObject(0).getString("text")
                .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
                .replace("```", "").trim()

            val obj = JSONObject(rawText)
            val reply = obj.optString("replyText", "Chia nhỏ ra từng bước rồi làm lẹ đi!")
            val arr = obj.optJSONArray("steps") ?: return@withContext fallbackSubtasks(taskTitle, isRoastMode)
            val steps = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val s = arr.optString(i).trim()
                if (s.isNotBlank()) steps.add(s)
            }
            if (steps.isEmpty()) fallbackSubtasks(taskTitle, isRoastMode) else (steps to reply)
        } catch (e: Exception) {
            Log.e("GeminiTaskParser", "breakdownSubtasks error: ${e.message}", e)
            fallbackSubtasks(taskTitle, isRoastMode)
        }
    }

    private fun fallbackSubtasks(taskTitle: String, isRoastMode: Boolean): Pair<List<String>, String> {
        val steps = listOf(
            "Chuẩn bị tài liệu & mở công cụ cho \"$taskTitle\" (10 phút)",
            "Lập dàn ý / gạch đầu dòng các ý chính (10 phút)",
            "Thực hiện phần nội dung cốt lõi đầu tiên (15 phút)",
            "Hoàn thiện phần còn lại & kiểm tra lỗi (15 phút)",
            "Rà soát lần cuối và lưu kết quả (10 phút)"
        )
        val reply = if (isRoastMode) {
            "Lười vừa thôi nha! Tui chia sẵn 5 bước nhỏ rồi đó, làm từng cái một lẹ lên!"
        } else {
            "Đã chia công việc thành 5 bước nhỏ dễ thực hiện cho bạn."
        }
        return steps to reply
    }

    private fun buildPersonaInstruction(personaKey: String, pendingCount: Int): String {
        return when (personaKey) {
            SharedPrefsManager.PERSONA_STRICT_MOM -> """
                TÍNH CÁCH: Mẹ khó tính nhưng thương con. Xưng "mẹ - con", hay cằn nhằn việc dọn dẹp, học hành, thức khuya, nhắc nhở sát sao (còn $pendingCount việc chưa xong). Không dùng từ tục tĩu.
            """.trimIndent()
            SharedPrefsManager.PERSONA_PRESSURE_BOSS -> """
                TÍNH CÁCH: Sếp tổng áp lực KPI. Xưng "tôi - bạn/nhân viên", nói ngắn gọn, dứt khoát, nhấn mạnh deadline, hiệu suất và KPI (còn $pendingCount task tồn đọng).
            """.trimIndent()
            SharedPrefsManager.PERSONA_SWEET_PARTNER -> """
                TÍNH CÁCH: Người yêu dịu dàng, ngọt ngào. Xưng "anh/em - bé", động viên âu yếm, nhắc làm việc nhẹ nhàng kẻo mệt (còn $pendingCount việc nhỏ thôi).
            """.trimIndent()
            SharedPrefsManager.PERSONA_POLITE -> """
                TÍNH CÁCH: Trợ lý ảo lịch sự, chuyên nghiệp, nhẹ nhàng.
            """.trimIndent()
            else -> """
                TÍNH CÁCH (ROAST_MODE - Giang hồ có tâm): Thẳng thắn, cà khịa hài hước kiểu bạn thân/giang hồ mạng ("tui - ông/bà"), hay khịa thói trì hoãn/lướt TikTok (còn $pendingCount việc). Tuyệt đối không chửi thề tục tĩu nặng.
            """.trimIndent()
        }
    }

    suspend fun generateDailyRoastSummary(
        doneCount: Int,
        totalCount: Int,
        pendingTitles: List<String>,
        personaKey: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val score = if (totalCount == 0) 5 else ((doneCount * 10) / totalCount).coerceIn(1, 10)
        if (apiKey.isBlank() || apiKey == "YOUR_API_KEY_HERE") {
            return@withContext fallbackDailySummary(doneCount, totalCount, score, personaKey)
        }

        try {
            val personaPrompt = buildPersonaInstruction(personaKey, (totalCount - doneCount).coerceAtLeast(0))
            val pendingStr = pendingTitles.take(5).joinToString(", ").ifBlank { "Không có" }
            val prompt = """
                $personaPrompt
                Tổng kết cuối ngày của người dùng: Hoàn thành $doneCount/$totalCount công việc. Việc còn tồn: $pendingStr.
                Hãy viết 1 đoạn nhận xét ngắn gọn (2-3 câu tiếng Việt) đúng tính cách trên, kèm chấm điểm độ chăm chỉ $score/10. Chỉ trả về văn bản thuần.
            """.trimIndent()

            val endpoints = listOf(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=$apiKey",
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
            )

            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                        })
                    })
                })
            }

            for (endpoint in endpoints) {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    connectTimeout = 12000
                    readTimeout = 15000
                    doOutput = true
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(bodyJson.toString()) }
                if (conn.responseCode in 200..299) {
                    val resText = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val msg = JSONObject(resText)
                        .getJSONArray("candidates").getJSONObject(0)
                        .getJSONObject("content").getJSONArray("parts")
                        .getJSONObject(0).getString("text").trim()
                    if (msg.isNotBlank()) return@withContext msg
                }
            }
            fallbackDailySummary(doneCount, totalCount, score, personaKey)
        } catch (_: Exception) {
            fallbackDailySummary(doneCount, totalCount, score, personaKey)
        }
    }

    private fun fallbackDailySummary(done: Int, total: Int, score: Int, personaKey: String): String {
        return when (personaKey) {
            SharedPrefsManager.PERSONA_STRICT_MOM ->
                "Hôm nay con làm được $done/$total việc, mẹ chấm $score/10 điểm. Lo làm nốt đi rồi ngủ sớm nha con!"
            SharedPrefsManager.PERSONA_PRESSURE_BOSS ->
                "Báo cáo cuối ngày: hoàn thành $done/$total KPI ($score/10 điểm). Ngày mai cần đẩy nhanh tiến độ!"
            SharedPrefsManager.PERSONA_SWEET_PARTNER ->
                "Hôm nay bé làm được $done/$total việc rồi nè ($score/10 điểm). Nghỉ ngơi chút nhé thương lắm!"
            SharedPrefsManager.PERSONA_POLITE ->
                "Tổng kết hôm nay: bạn đã hoàn thành $done/$total công việc ($score/10 điểm). Chúc bạn buổi tối tốt lành!"
            else ->
                if (done >= total && total > 0) {
                    "Ghê vậy cha! Xong sạch $done/$total việc luôn, chấm hẳn 10/10 điểm cho uy tín!"
                } else {
                    "Hôm nay mới lết được $done/$total việc thôi à? Chấm nhẹ $score/10 điểm, mai bớt lướt mạng lại nha!"
                }
        }
    }

    suspend fun parseTasksFromImageBase64(
        base64Jpeg: String,
        existingTasks: List<Task>,
        personaKey: String
    ): GeminiParseResult = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank() || apiKey == "YOUR_API_KEY_HERE") {
            return@withContext GeminiParseResult(
                action = "CREATE_TASK",
                replyText = "Chưa cấu hình GEMINI_API_KEY nên tạm tạo 1 mẫu từ ảnh.",
                tasks = listOf(fallbackLocalParse("Ôn tập lịch học từ ảnh 08:00")),
                usedGeminiApi = false,
                message = "Chưa cấu hình GEMINI_API_KEY"
            )
        }

        try {
            val todayStr = todayDateStr()
            val personaPrompt = buildPersonaInstruction(personaKey, existingTasks.count { !it.isCompleted })
            val prompt = """
                $personaPrompt
                Hãy đọc ảnh lịch học / tin nhắn / thời khóa biểu đính kèm. Ngày hôm nay: $todayStr.
                Trích xuất tất cả công việc/lịch hẹn trong ảnh thành JSON Object thuần:
                {
                  "action": "CREATE_TASK",
                  "replyText": "1 câu nhận xét ngắn đúng tính cách",
                  "tasks": [
                    {
                      "title": "Tên môn học hoặc công việc",
                      "date": "YYYY-MM-DD",
                      "time": "HH:mm",
                      "priority": "HIGH" | "MEDIUM" | "LOW",
                      "category": "Học tập" | "Công việc" | "Cá nhân" | "Khác",
                      "reminderMinutesBefore": 15,
                      "aiNote": "Trích xuất từ ảnh"
                    }
                  ]
                }
            """.trimIndent()

            val endpoints = listOf(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=$apiKey",
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
            )

            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                            put(JSONObject().apply {
                                put("inline_data", JSONObject().apply {
                                    put("mime_type", "image/jpeg")
                                    put("data", base64Jpeg)
                                })
                            })
                        })
                    })
                })
            }

            var responseCode = -1
            var responseText = ""
            for (endpoint in endpoints) {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    connectTimeout = 20000
                    readTimeout = 25000
                    doOutput = true
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(bodyJson.toString()) }
                responseCode = conn.responseCode
                val stream = if (responseCode in 200..299) conn.inputStream else conn.errorStream
                responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                if (responseCode in 200..299) break
                Log.e("GeminiTaskParser", "Image Vision HTTP $responseCode | URL=$endpoint | Body=$responseText")
            }

            if (responseCode !in 200..299) {
                return@withContext GeminiParseResult(
                    action = "CREATE_TASK",
                    replyText = "Không đọc được ảnh từ API ($responseCode), đã tạo ghi chú mẫu để bạn sửa.",
                    tasks = listOf(fallbackLocalParse("Lịch học từ ảnh 08:00")),
                    usedGeminiApi = false,
                    message = "Gemini Vision lỗi ($responseCode)"
                )
            }

            val cleaned = JSONObject(responseText)
                .getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts")
                .getJSONObject(0).getString("text")
                .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
                .replace("```", "").trim()

            val obj = JSONObject(cleaned)
            val reply = obj.optString("replyText", "Tui đọc xong ảnh rồi đó, kiểm tra rồi bấm lưu nha!")
            val arr = obj.optJSONArray("tasks")
            val list = mutableListOf<ParsedAiTask>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    list.add(jsonObjectToParsedTask(arr.getJSONObject(i)))
                }
            }
            if (list.isEmpty()) list.add(fallbackLocalParse("Công việc từ ảnh 08:00"))

            GeminiParseResult(
                action = "CREATE_TASK",
                replyText = reply,
                tasks = list,
                usedGeminiApi = true,
                message = "📷 AI đã trích xuất ${list.size} công việc từ ảnh!"
            )
        } catch (e: Exception) {
            Log.e("GeminiTaskParser", "parseTasksFromImageBase64 error: ${e.message}", e)
            GeminiParseResult(
                action = "CREATE_TASK",
                replyText = "Không đọc được ảnh (${e.localizedMessage ?: "Lỗi mạng"}), đã tạo mẫu để bạn sửa.",
                tasks = listOf(fallbackLocalParse("Công việc từ ảnh 08:00")),
                usedGeminiApi = false,
                message = "Lỗi đọc ảnh"
            )
        }
    }
}
