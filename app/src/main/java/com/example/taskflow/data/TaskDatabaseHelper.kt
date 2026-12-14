package com.example.taskflow.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.Calendar

class TaskDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "taskflow.db"
        private const val DATABASE_VERSION = 5

        private const val TABLE_USERS = "users"
        private const val COLUMN_USER_EMAIL = "email"
        private const val COLUMN_USER_NAME = "name"
        private const val COLUMN_USER_PASSWORD = "password"
        private const val COLUMN_USER_AVATAR = "avatarIndex"
        private const val COLUMN_USER_ROLE = "role"
        private const val COLUMN_USER_TOTAL_POINTS = "totalPoints"
        private const val COLUMN_USER_LOCKED = "isLocked"
        private const val COLUMN_USER_CREATED_AT = "createdAt"

        private const val TABLE_POINT_TX = "point_transactions"
        private const val TABLE_EVENT_SUBMISSIONS = "event_submissions"
        private const val TABLE_GIFTS = "gifts"
        private const val TABLE_GIFT_REDEMPTIONS = "gift_redemptions"

        fun getCurrentMonthYear(): String {
            val cal = Calendar.getInstance()
            return String.format(java.util.Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        }

        private const val TABLE_TASKS = "tasks"
        private const val COLUMN_TASK_ID = "id"
        private const val COLUMN_TASK_USER_ID = "userId"
        private const val COLUMN_TASK_TITLE = "title"
        private const val COLUMN_TASK_DESC = "description"
        private const val COLUMN_TASK_DATE = "date"
        private const val COLUMN_TASK_CREATED_AT = "createdAt"
        private const val COLUMN_TASK_TIME = "time"
        private const val COLUMN_TASK_CATEGORY = "category"
        private const val COLUMN_TASK_PRIORITY = "priority"
        private const val COLUMN_TASK_STATUS = "status"
        private const val COLUMN_TASK_COMPLETED = "isCompleted"
        private const val COLUMN_TASK_PINNED = "isPinned"
        private const val COLUMN_TASK_HAS_REMINDER = "hasReminder"
        private const val COLUMN_TASK_REMINDER_MINUTES = "reminderMinutes"
        private const val COLUMN_TASK_LOCATION_NAME = "locationName"
        private const val COLUMN_TASK_LOCATION_ADDRESS = "locationAddress"
        private const val COLUMN_TASK_LOCATION_RADIUS = "locationRadius"
        private const val COLUMN_TASK_NOTIFY_LEAVE = "notifyOnLeave"
        private const val COLUMN_TASK_NOTE = "note"

        private const val TABLE_CHECKLIST = "checklist_items"
        private const val COLUMN_CHECKLIST_ID = "id"
        private const val COLUMN_CHECKLIST_TASK_ID = "taskId"
        private const val COLUMN_CHECKLIST_TITLE = "title"
        private const val COLUMN_CHECKLIST_COMPLETED = "isCompleted"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createUsersTable = """
            CREATE TABLE $TABLE_USERS (
                $COLUMN_USER_EMAIL TEXT PRIMARY KEY,
                $COLUMN_USER_NAME TEXT,
                $COLUMN_USER_PASSWORD TEXT,
                $COLUMN_USER_AVATAR INTEGER,
                $COLUMN_USER_ROLE TEXT DEFAULT 'user',
                $COLUMN_USER_TOTAL_POINTS INTEGER DEFAULT 0,
                $COLUMN_USER_LOCKED INTEGER DEFAULT 0,
                $COLUMN_USER_CREATED_AT INTEGER DEFAULT 0
            )
        """.trimIndent()
        db.execSQL(createUsersTable)

        val createTasksTable = """
            CREATE TABLE $TABLE_TASKS (
                $COLUMN_TASK_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_TASK_USER_ID TEXT DEFAULT 'default_user',
                $COLUMN_TASK_TITLE TEXT,
                $COLUMN_TASK_DESC TEXT,
                $COLUMN_TASK_DATE INTEGER,
                $COLUMN_TASK_CREATED_AT INTEGER,
                $COLUMN_TASK_TIME TEXT,
                $COLUMN_TASK_CATEGORY TEXT,
                $COLUMN_TASK_PRIORITY TEXT,
                $COLUMN_TASK_STATUS TEXT,
                $COLUMN_TASK_COMPLETED INTEGER,
                $COLUMN_TASK_PINNED INTEGER,
                $COLUMN_TASK_HAS_REMINDER INTEGER,
                $COLUMN_TASK_REMINDER_MINUTES INTEGER,
                $COLUMN_TASK_LOCATION_NAME TEXT,
                $COLUMN_TASK_LOCATION_ADDRESS TEXT,
                $COLUMN_TASK_LOCATION_RADIUS INTEGER,
                $COLUMN_TASK_NOTIFY_LEAVE INTEGER,
                $COLUMN_TASK_NOTE TEXT
            )
        """.trimIndent()
        db.execSQL(createTasksTable)

        val createChecklistTable = """
            CREATE TABLE $TABLE_CHECKLIST (
                $COLUMN_CHECKLIST_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_CHECKLIST_TASK_ID INTEGER,
                $COLUMN_CHECKLIST_TITLE TEXT,
                $COLUMN_CHECKLIST_COMPLETED INTEGER,
                FOREIGN KEY($COLUMN_CHECKLIST_TASK_ID) REFERENCES $TABLE_TASKS($COLUMN_TASK_ID) ON DELETE CASCADE
            )
        """.trimIndent()
        db.execSQL(createChecklistTable)

        createGamificationTables(db)
        seedDemoData(db, "default_user")
        seedGamificationData(db)
    }

    private fun createGamificationTables(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $TABLE_POINT_TX (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                userEmail TEXT,
                points INTEGER,
                source TEXT,
                description TEXT,
                monthYear TEXT,
                createdAt INTEGER
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $TABLE_EVENT_SUBMISSIONS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                userEmail TEXT,
                eventTitle TEXT,
                durationSeconds INTEGER,
                pointsAwarded INTEGER,
                status TEXT DEFAULT 'approved',
                createdAt INTEGER
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $TABLE_GIFTS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT,
                description TEXT,
                pointsRequired INTEGER,
                stock INTEGER,
                category TEXT,
                createdAt INTEGER
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $TABLE_GIFT_REDEMPTIONS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                userEmail TEXT,
                giftId INTEGER,
                giftName TEXT,
                pointsSpent INTEGER,
                monthYear TEXT,
                status TEXT DEFAULT 'pending',
                createdAt INTEGER
            )
        """.trimIndent())
    }

    private fun seedDemoData(db: SQLiteDatabase, defaultUserId: String) {
        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayMillis = todayCal.timeInMillis
        val createdMillis = todayMillis - 3L * 24 * 60 * 60 * 1000L
        val tomorrowMillis = todayMillis + 1L * 24 * 60 * 60 * 1000L

        val task1Id = insertSeedTask(
            db = db,
            task = Task(
                userId = defaultUserId,
                title = "Hoàn thành Báo cáo II – Lập trình DTDĐ",
                description = "Nhóm 18 · Lập trình trên thiết bị di động. Chuẩn bị app demo, báo cáo, ảnh màn hình và slide.",
                date = todayMillis,
                createdAt = createdMillis,
                time = "14:00",
                category = "Học tập",
                priority = "Cao",
                status = "Đang làm",
                isCompleted = false,
                isPinned = true,
                hasReminder = true,
                reminderMinutes = 15,
                locationName = "Thư viện ĐH Sư phạm Kỹ thuật",
                locationAddress = "Võ Văn Ngân, Thủ Đức",
                locationRadius = 300,
                note = "Hoàn thiện giao diện TaskFlow, chụp ảnh demo và cập nhật slide trước buổi báo cáo. Phân công nhóm kiểm tra các chức năng thêm, sửa, xóa và thống kê."
            )
        )

        insertSeedChecklist(db, task1Id.toInt(), "Vẽ danh sách màn hình", true)
        insertSeedChecklist(db, task1Id.toInt(), "Chụp ảnh demo Figma", true)
        insertSeedChecklist(db, task1Id.toInt(), "Làm slide", false)
        insertSeedChecklist(db, task1Id.toInt(), "Cập nhật Trello", false)

        insertSeedTask(
            db = db,
            task = Task(
                userId = defaultUserId,
                title = "Họp nhóm phân công Trello",
                description = "Thảo luận phân chia công việc tuần tới và cập nhật tiến độ nhóm 18.",
                date = todayMillis,
                createdAt = createdMillis,
                time = "15:30",
                category = "Học tập",
                priority = "Trung bình",
                status = "Chưa hoàn thành",
                isCompleted = false,
                isPinned = false
            )
        )

        insertSeedTask(
            db = db,
            task = Task(
                userId = defaultUserId,
                title = "Nộp bài Phân tích thiết kế hệ thống",
                description = "Kiểm tra lại sơ đồ Use Case, Class Diagram và xuất file PDF nộp LMS.",
                date = todayMillis,
                createdAt = createdMillis,
                time = "18:00",
                category = "Học tập",
                priority = "Cao",
                status = "Chưa hoàn thành",
                isCompleted = false,
                isPinned = false
            )
        )

        insertSeedTask(
            db = db,
            task = Task(
                userId = defaultUserId,
                title = "Tập gym 45 phút",
                description = "Khởi động 10 phút, tập cardio và cơ vai 35 phút.",
                date = todayMillis,
                createdAt = createdMillis,
                time = "19:30",
                category = "Cá nhân",
                priority = "Thấp",
                status = "Chưa hoàn thành",
                isCompleted = false,
                isPinned = false
            )
        )

        insertSeedTask(
            db = db,
            task = Task(
                userId = defaultUserId,
                title = "Mua quà sinh nhật mẹ",
                description = "Chọn khăn lụa và bó hoa tươi tại cửa hàng.",
                date = tomorrowMillis,
                createdAt = todayMillis,
                time = "09:00",
                category = "Cá nhân",
                priority = "Trung bình",
                status = "Chưa hoàn thành",
                isCompleted = false,
                isPinned = false
            )
        )

        insertSeedTask(
            db = db,
            task = Task(
                userId = defaultUserId,
                title = "Ôn thi Cơ sở dữ liệu",
                description = "Ôn chương chuẩn hóa lược đồ quan hệ và truy vấn SQL.",
                date = todayMillis,
                createdAt = createdMillis,
                time = "08:00",
                category = "Học tập",
                priority = "Trung bình",
                status = "Hoàn thành",
                isCompleted = true
            )
        )

        insertSeedTask(
            db = db,
            task = Task(
                userId = defaultUserId,
                title = "Đọc tài liệu Material Design 3",
                description = "Xem hướng dẫn hệ thống màu sắc Light/Dark Mode.",
                date = todayMillis,
                createdAt = createdMillis,
                time = "09:30",
                category = "Học tập",
                priority = "Thấp",
                status = "Hoàn thành",
                isCompleted = true
            )
        )

        insertSeedTask(
            db = db,
            task = Task(
                userId = defaultUserId,
                title = "Gửi email xác nhận đề tài nhóm 18",
                description = "Gửi danh sách thành viên và đề tài TaskFlow cho giảng viên.",
                date = todayMillis,
                createdAt = createdMillis,
                time = "10:30",
                category = "Công việc",
                priority = "Cao",
                status = "Hoàn thành",
                isCompleted = true
            )
        )
    }

    private fun insertSeedTask(db: SQLiteDatabase, task: Task): Long {
        return db.insert(TABLE_TASKS, null, taskToContentValues(task))
    }

    private fun insertSeedChecklist(db: SQLiteDatabase, taskId: Int, title: String, completed: Boolean) {
        val cv = ContentValues().apply {
            put(COLUMN_CHECKLIST_TASK_ID, taskId)
            put(COLUMN_CHECKLIST_TITLE, title)
            put(COLUMN_CHECKLIST_COMPLETED, if (completed) 1 else 0)
        }
        db.insert(TABLE_CHECKLIST, null, cv)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CHECKLIST")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_TASKS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_USERS")
        onCreate(db)
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        try {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS $TABLE_USERS (
                    $COLUMN_USER_EMAIL TEXT PRIMARY KEY,
                    $COLUMN_USER_NAME TEXT,
                    $COLUMN_USER_PASSWORD TEXT,
                    $COLUMN_USER_AVATAR INTEGER
                )
            """.trimIndent())
        } catch (_: Exception) {}

        try {
            db.execSQL("ALTER TABLE $TABLE_TASKS ADD COLUMN $COLUMN_TASK_USER_ID TEXT DEFAULT 'default_user'")
        } catch (_: Exception) {}

        try { db.execSQL("ALTER TABLE $TABLE_USERS ADD COLUMN $COLUMN_USER_ROLE TEXT DEFAULT 'user'") } catch (_: Exception) {}
        try { db.execSQL("ALTER TABLE $TABLE_USERS ADD COLUMN $COLUMN_USER_TOTAL_POINTS INTEGER DEFAULT 0") } catch (_: Exception) {}
        try { db.execSQL("ALTER TABLE $TABLE_USERS ADD COLUMN $COLUMN_USER_LOCKED INTEGER DEFAULT 0") } catch (_: Exception) {}
        try { db.execSQL("ALTER TABLE $TABLE_USERS ADD COLUMN $COLUMN_USER_CREATED_AT INTEGER DEFAULT 0") } catch (_: Exception) {}

        createGamificationTables(db)
        seedGamificationData(db)
    }

    private fun seedGamificationData(db: SQLiteDatabase) {
        val now = System.currentTimeMillis()
        val month = getCurrentMonthYear()

        fun seedUserIfMissing(email: String, name: String, pass: String, avatar: Int, role: String, pts: Int) {
            val c = db.rawQuery("SELECT 1 FROM $TABLE_USERS WHERE $COLUMN_USER_EMAIL=?", arrayOf(email))
            val exists = c.moveToFirst()
            c.close()
            if (!exists) {
                val cv = ContentValues().apply {
                    put(COLUMN_USER_EMAIL, email)
                    put(COLUMN_USER_NAME, name)
                    put(COLUMN_USER_PASSWORD, pass)
                    put(COLUMN_USER_AVATAR, avatar)
                    put(COLUMN_USER_ROLE, role)
                    put(COLUMN_USER_TOTAL_POINTS, pts)
                    put(COLUMN_USER_LOCKED, 0)
                    put(COLUMN_USER_CREATED_AT, now)
                }
                db.insert(TABLE_USERS, null, cv)
                if (pts > 0) {
                    val tx = ContentValues().apply {
                        put("userEmail", email)
                        put("points", pts)
                        put("source", "focus")
                        put("description", "Điểm tích lũy tập trung & sự kiện tháng $month")
                        put("monthYear", month)
                        put("createdAt", now)
                    }
                    db.insert(TABLE_POINT_TX, null, tx)
                }
            }
        }

        seedUserIfMissing("admin@taskflow.com", "Quản trị viên TaskFlow", "admin123", 0, "admin", 0)
        seedUserIfMissing("vu@taskflow.com", "Huỳnh Công Vũ", "123456", 0, "user", 320)
        seedUserIfMissing("thinh@taskflow.com", "Nguyễn Quốc Thịnh", "123456", 1, "user", 275)
        seedUserIfMissing("minh@taskflow.com", "Trần Minh Anh", "123456", 2, "user", 210)
        seedUserIfMissing("lan@taskflow.com", "Lê Ngọc Lan", "123456", 3, "user", 165)

        val giftCursor = db.rawQuery("SELECT COUNT(*) FROM $TABLE_GIFTS", null)
        var giftCount = 0
        if (giftCursor.moveToFirst()) giftCount = giftCursor.getInt(0)
        giftCursor.close()

        if (giftCount == 0) {
            val defaultGifts = listOf(
                Triple("Vở Note TaskFlow (In logo)", "Sổ tay bìa cứng A5 in logo TaskFlow, 200 trang giấy kem cao cấp", 150) to 25,
                Triple("Bút Bi TaskFlow (In logo)", "Bút bi kim loại mực xanh khắc/in logo TaskFlow Nhóm 18", 80) to 50,
                Triple("Móc Khóa TaskFlow (In logo)", "Móc khóa mica/acrylic trong suốt in logo TaskFlow", 60) to 40,
                Triple("Bình Nước TaskFlow (In logo)", "Bình giữ nhiệt 500ml in logo TaskFlow màu xanh dương", 300) to 15,
                Triple("Túi Tote TaskFlow (In logo)", "Túi vải canvas đựng laptop/sách vở in logo TaskFlow", 250) to 20
            )
            for ((info, stock) in defaultGifts) {
                val cv = ContentValues().apply {
                    put("name", info.first)
                    put("description", info.second)
                    put("pointsRequired", info.third)
                    put("stock", stock)
                    put("category", "In logo TaskFlow")
                    put("createdAt", now)
                }
                db.insert(TABLE_GIFTS, null, cv)
            }
        }
    }

    private fun getColString(cursor: Cursor, colName: String, defVal: String = ""): String {
        val idx = cursor.getColumnIndex(colName)
        return if (idx != -1 && !cursor.isNull(idx)) cursor.getString(idx) else defVal
    }

    private fun getColInt(cursor: Cursor, colName: String, defVal: Int = 0): Int {
        val idx = cursor.getColumnIndex(colName)
        return if (idx != -1 && !cursor.isNull(idx)) cursor.getInt(idx) else defVal
    }

    private fun getColLong(cursor: Cursor, colName: String, defVal: Long = 0L): Long {
        val idx = cursor.getColumnIndex(colName)
        return if (idx != -1 && !cursor.isNull(idx)) cursor.getLong(idx) else defVal
    }

    private fun taskToContentValues(task: Task): ContentValues {
        return ContentValues().apply {
            put(COLUMN_TASK_USER_ID, if (task.userId.isNotBlank()) task.userId else "default_user")
            put(COLUMN_TASK_TITLE, task.title)
            put(COLUMN_TASK_DESC, task.description)
            put(COLUMN_TASK_DATE, task.date)
            put(COLUMN_TASK_CREATED_AT, task.createdAt)
            put(COLUMN_TASK_TIME, task.time)
            put(COLUMN_TASK_CATEGORY, task.category)
            put(COLUMN_TASK_PRIORITY, task.priority)
            put(COLUMN_TASK_STATUS, if (task.isCompleted) "Hoàn thành" else task.status)
            put(COLUMN_TASK_COMPLETED, if (task.isCompleted) 1 else 0)
            put(COLUMN_TASK_PINNED, if (task.isPinned) 1 else 0)
            put(COLUMN_TASK_HAS_REMINDER, if (task.hasReminder) 1 else 0)
            put(COLUMN_TASK_REMINDER_MINUTES, task.reminderMinutes)
            put(COLUMN_TASK_LOCATION_NAME, task.locationName)
            put(COLUMN_TASK_LOCATION_ADDRESS, task.locationAddress)
            put(COLUMN_TASK_LOCATION_RADIUS, task.locationRadius)
            put(COLUMN_TASK_NOTIFY_LEAVE, if (task.notifyOnLeave) 1 else 0)
            put(COLUMN_TASK_NOTE, task.note)
        }
    }

    private fun cursorToTask(cursor: Cursor): Task {
        return Task(
            id = getColInt(cursor, COLUMN_TASK_ID, 0),
            userId = getColString(cursor, COLUMN_TASK_USER_ID, "default_user"),
            title = getColString(cursor, COLUMN_TASK_TITLE, ""),
            description = getColString(cursor, COLUMN_TASK_DESC, ""),
            date = getColLong(cursor, COLUMN_TASK_DATE, System.currentTimeMillis()),
            createdAt = getColLong(cursor, COLUMN_TASK_CREATED_AT, System.currentTimeMillis()),
            time = getColString(cursor, COLUMN_TASK_TIME, "08:00"),
            category = getColString(cursor, COLUMN_TASK_CATEGORY, "Học tập"),
            priority = getColString(cursor, COLUMN_TASK_PRIORITY, "Cao"),
            status = getColString(cursor, COLUMN_TASK_STATUS, "Chưa hoàn thành"),
            isCompleted = getColInt(cursor, COLUMN_TASK_COMPLETED, 0) == 1,
            isPinned = getColInt(cursor, COLUMN_TASK_PINNED, 0) == 1,
            hasReminder = getColInt(cursor, COLUMN_TASK_HAS_REMINDER, 0) == 1,
            reminderMinutes = getColInt(cursor, COLUMN_TASK_REMINDER_MINUTES, 15),
            locationName = getColString(cursor, COLUMN_TASK_LOCATION_NAME, ""),
            locationAddress = getColString(cursor, COLUMN_TASK_LOCATION_ADDRESS, ""),
            locationRadius = getColInt(cursor, COLUMN_TASK_LOCATION_RADIUS, 300),
            notifyOnLeave = getColInt(cursor, COLUMN_TASK_NOTIFY_LEAVE, 0) == 1,
            note = getColString(cursor, COLUMN_TASK_NOTE, "")
        )
    }

    private fun cursorToUser(cursor: Cursor): User {
        return User(
            email = getColString(cursor, COLUMN_USER_EMAIL, ""),
            name = getColString(cursor, COLUMN_USER_NAME, ""),
            password = getColString(cursor, COLUMN_USER_PASSWORD, ""),
            avatarIndex = getColInt(cursor, COLUMN_USER_AVATAR, 0),
            role = getColString(cursor, COLUMN_USER_ROLE, "user"),
            totalPoints = getColInt(cursor, COLUMN_USER_TOTAL_POINTS, 0),
            isLocked = getColInt(cursor, COLUMN_USER_LOCKED, 0) == 1,
            createdAt = getColLong(cursor, COLUMN_USER_CREATED_AT, 0L)
        )
    }

    // User management methods
    fun registerUser(user: User): Boolean {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COLUMN_USER_EMAIL, user.email.trim().lowercase())
            put(COLUMN_USER_NAME, user.name)
            put(COLUMN_USER_PASSWORD, user.password)
            put(COLUMN_USER_AVATAR, user.avatarIndex)
            put(COLUMN_USER_ROLE, user.role)
            put(COLUMN_USER_TOTAL_POINTS, user.totalPoints)
            put(COLUMN_USER_LOCKED, if (user.isLocked) 1 else 0)
            put(COLUMN_USER_CREATED_AT, user.createdAt)
        }
        val result = db.insertWithOnConflict(TABLE_USERS, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        return result != -1L
    }

    fun loginUser(email: String, pass: String): User? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_USERS, null,
            "$COLUMN_USER_EMAIL=? AND $COLUMN_USER_PASSWORD=?",
            arrayOf(email.trim().lowercase(), pass),
            null, null, null
        )
        var user: User? = null
        if (cursor.moveToFirst()) {
            user = cursorToUser(cursor)
        }
        cursor.close()
        return user
    }

    fun getUserByEmail(email: String): User? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_USERS, null,
            "$COLUMN_USER_EMAIL=?",
            arrayOf(email.trim().lowercase()),
            null, null, null
        )
        var user: User? = null
        if (cursor.moveToFirst()) {
            user = cursorToUser(cursor)
        }
        cursor.close()
        return user
    }

    fun updatePassword(email: String, newPass: String): Boolean {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COLUMN_USER_PASSWORD, newPass)
        }
        val rows = db.update(TABLE_USERS, cv, "$COLUMN_USER_EMAIL=?", arrayOf(email.trim().lowercase()))
        return rows > 0
    }

    fun insertTask(task: Task): Long {
        return try {
            if (task.userId.isBlank()) {
                task.userId = "default_user"
            }
            writableDatabase.insert(TABLE_TASKS, null, taskToContentValues(task))
        } catch (e: Exception) {
            android.util.Log.e("TaskDatabaseHelper", "insertTask failed: ${e.message}", e)
            -1L
        }
    }

    fun getAllTasks(userId: String = "default_user"): List<Task> {
        val list = mutableListOf<Task>()
        val orderBy = """
            $COLUMN_TASK_COMPLETED ASC,
            $COLUMN_TASK_DATE ASC,
            $COLUMN_TASK_TIME ASC,
            CASE $COLUMN_TASK_PRIORITY
                WHEN 'Cao' THEN 1
                WHEN 'Trung bình' THEN 2
                ELSE 3
            END ASC,
            $COLUMN_TASK_PINNED DESC
        """.trimIndent()
        val cursor = readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_TASKS WHERE $COLUMN_TASK_USER_ID=? ORDER BY $orderBy",
            arrayOf(userId)
        )
        if (cursor.moveToFirst()) {
            do {
                list.add(cursorToTask(cursor))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun getTaskById(id: Int): Task? {
        val cursor = readableDatabase.query(
            TABLE_TASKS, null, "$COLUMN_TASK_ID=?", arrayOf(id.toString()), null, null, null
        )
        var task: Task? = null
        if (cursor.moveToFirst()) {
            task = cursorToTask(cursor)
        }
        cursor.close()
        return task
    }

    fun updateTask(task: Task): Int {
        return writableDatabase.update(
            TABLE_TASKS, taskToContentValues(task), "$COLUMN_TASK_ID=?", arrayOf(task.id.toString())
        )
    }

    fun deleteTask(id: Int): Int {
        writableDatabase.delete(TABLE_CHECKLIST, "$COLUMN_CHECKLIST_TASK_ID=?", arrayOf(id.toString()))
        return writableDatabase.delete(TABLE_TASKS, "$COLUMN_TASK_ID=?", arrayOf(id.toString()))
    }

    fun getChecklistForTask(taskId: Int): List<ChecklistItem> {
        val items = mutableListOf<ChecklistItem>()
        val cursor = readableDatabase.query(
            TABLE_CHECKLIST, null, "$COLUMN_CHECKLIST_TASK_ID=?", arrayOf(taskId.toString()), null, null, "$COLUMN_CHECKLIST_ID ASC"
        )
        if (cursor.moveToFirst()) {
            do {
                items.add(
                    ChecklistItem(
                        id = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_CHECKLIST_ID)),
                        taskId = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_CHECKLIST_TASK_ID)),
                        title = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CHECKLIST_TITLE)) ?: "",
                        isCompleted = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_CHECKLIST_COMPLETED)) == 1
                    )
                )
            } while (cursor.moveToNext())
        }
        cursor.close()
        return items
    }

    fun replaceChecklistForTask(taskId: Int, items: List<ChecklistItem>) {
        val db = writableDatabase
        db.delete(TABLE_CHECKLIST, "$COLUMN_CHECKLIST_TASK_ID=?", arrayOf(taskId.toString()))
        for (item in items) {
            if (item.title.isNotBlank()) {
                val cv = ContentValues().apply {
                    put(COLUMN_CHECKLIST_TASK_ID, taskId)
                    put(COLUMN_CHECKLIST_TITLE, item.title.trim())
                    put(COLUMN_CHECKLIST_COMPLETED, if (item.isCompleted) 1 else 0)
                }
                db.insert(TABLE_CHECKLIST, null, cv)
            }
        }
    }

    fun updateChecklistItem(item: ChecklistItem) {
        val cv = ContentValues().apply {
            put(COLUMN_CHECKLIST_TITLE, item.title)
            put(COLUMN_CHECKLIST_COMPLETED, if (item.isCompleted) 1 else 0)
        }
        writableDatabase.update(TABLE_CHECKLIST, cv, "$COLUMN_CHECKLIST_ID=?", arrayOf(item.id.toString()))
    }

    // ==================== ADMIN & USER MANAGEMENT ====================

    fun getAllUsers(): List<User> {
        val list = mutableListOf<User>()
        val cursor = readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_USERS ORDER BY $COLUMN_USER_ROLE ASC, $COLUMN_USER_TOTAL_POINTS DESC",
            null
        )
        if (cursor.moveToFirst()) {
            do {
                list.add(cursorToUser(cursor))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun updateUserAdmin(email: String, name: String, role: String, isLocked: Boolean): Boolean {
        val cv = ContentValues().apply {
            put(COLUMN_USER_NAME, name.trim())
            put(COLUMN_USER_ROLE, role)
            put(COLUMN_USER_LOCKED, if (isLocked) 1 else 0)
        }
        return writableDatabase.update(TABLE_USERS, cv, "$COLUMN_USER_EMAIL=?", arrayOf(email.trim().lowercase())) > 0
    }

    fun deleteUser(email: String): Boolean {
        val normalized = email.trim().lowercase()
        writableDatabase.delete(TABLE_POINT_TX, "userEmail=?", arrayOf(normalized))
        writableDatabase.delete(TABLE_EVENT_SUBMISSIONS, "userEmail=?", arrayOf(normalized))
        writableDatabase.delete(TABLE_GIFT_REDEMPTIONS, "userEmail=?", arrayOf(normalized))
        return writableDatabase.delete(TABLE_USERS, "$COLUMN_USER_EMAIL=?", arrayOf(normalized)) > 0
    }

    // ==================== POINTS & MONTHLY LEADERBOARD ====================

    fun addPointTransaction(
        userEmail: String,
        points: Int,
        source: String,
        description: String,
        monthYear: String = getCurrentMonthYear()
    ): Boolean {
        if (points == 0) return false
        val normalized = userEmail.trim().lowercase()
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cv = ContentValues().apply {
                put("userEmail", normalized)
                put("points", points)
                put("source", source)
                put("description", description)
                put("monthYear", monthYear)
                put("createdAt", System.currentTimeMillis())
            }
            db.insert(TABLE_POINT_TX, null, cv)

            val currentTotal = getUserTotalPoints(normalized)
            val newTotal = (currentTotal + points).coerceAtLeast(0)
            val userCv = ContentValues().apply {
                put(COLUMN_USER_TOTAL_POINTS, newTotal)
            }
            db.update(TABLE_USERS, userCv, "$COLUMN_USER_EMAIL=?", arrayOf(normalized))
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun getUserTotalPoints(email: String): Int {
        val cursor = readableDatabase.rawQuery(
            "SELECT $COLUMN_USER_TOTAL_POINTS FROM $TABLE_USERS WHERE $COLUMN_USER_EMAIL=?",
            arrayOf(email.trim().lowercase())
        )
        var pts = 0
        if (cursor.moveToFirst()) {
            pts = cursor.getInt(0)
        }
        cursor.close()
        return pts
    }

    fun getUserMonthlyPoints(email: String, monthYear: String = getCurrentMonthYear()): Int {
        val cursor = readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(points), 0) FROM $TABLE_POINT_TX WHERE userEmail=? AND monthYear=? AND points > 0",
            arrayOf(email.trim().lowercase(), monthYear)
        )
        var pts = 0
        if (cursor.moveToFirst()) {
            pts = cursor.getInt(0)
        }
        cursor.close()
        return pts
    }

    fun getPointHistoryForUser(email: String): List<PointTransaction> {
        val list = mutableListOf<PointTransaction>()
        val cursor = readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_POINT_TX WHERE userEmail=? ORDER BY createdAt DESC LIMIT 50",
            arrayOf(email.trim().lowercase())
        )
        if (cursor.moveToFirst()) {
            do {
                list.add(
                    PointTransaction(
                        id = getColInt(cursor, "id"),
                        userEmail = getColString(cursor, "userEmail"),
                        points = getColInt(cursor, "points"),
                        source = getColString(cursor, "source"),
                        description = getColString(cursor, "description"),
                        monthYear = getColString(cursor, "monthYear"),
                        createdAt = getColLong(cursor, "createdAt")
                    )
                )
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun getMonthlyLeaderboard(monthYear: String = getCurrentMonthYear()): List<LeaderboardEntry> {
        val list = mutableListOf<LeaderboardEntry>()
        val query = """
            SELECT u.$COLUMN_USER_EMAIL, u.$COLUMN_USER_NAME, u.$COLUMN_USER_AVATAR, u.$COLUMN_USER_TOTAL_POINTS,
                   COALESCE(SUM(CASE WHEN p.monthYear = ? AND p.points > 0 THEN p.points ELSE 0 END), 0) AS monthlyPts
            FROM $TABLE_USERS u
            LEFT JOIN $TABLE_POINT_TX p ON u.$COLUMN_USER_EMAIL = p.userEmail
            WHERE u.$COLUMN_USER_ROLE != 'admin'
            GROUP BY u.$COLUMN_USER_EMAIL
            ORDER BY monthlyPts DESC, u.$COLUMN_USER_TOTAL_POINTS DESC, u.$COLUMN_USER_NAME ASC
        """.trimIndent()
        val cursor = readableDatabase.rawQuery(query, arrayOf(monthYear))
        var rank = 1
        if (cursor.moveToFirst()) {
            do {
                list.add(
                    LeaderboardEntry(
                        rank = rank++,
                        userEmail = cursor.getString(0) ?: "",
                        userName = cursor.getString(1) ?: "",
                        avatarIndex = cursor.getInt(2),
                        totalPoints = cursor.getInt(3),
                        monthlyPoints = cursor.getInt(4)
                    )
                )
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun recordEventSubmission(userEmail: String, eventTitle: String, durationSeconds: Int, pointsAwarded: Int): Boolean {
        val normalized = userEmail.trim().lowercase()
        val cv = ContentValues().apply {
            put("userEmail", normalized)
            put("eventTitle", eventTitle)
            put("durationSeconds", durationSeconds)
            put("pointsAwarded", pointsAwarded)
            put("status", "approved")
            put("createdAt", System.currentTimeMillis())
        }
        writableDatabase.insert(TABLE_EVENT_SUBMISSIONS, null, cv)
        return addPointTransaction(
            userEmail = normalized,
            points = pointsAwarded,
            source = "random_event",
            description = "Sự kiện ngẫu nhiên: $eventTitle"
        )
    }

    // ==================== GIFTS & REDEMPTIONS ====================

    fun getAllGifts(): List<Gift> {
        val list = mutableListOf<Gift>()
        val cursor = readableDatabase.rawQuery("SELECT * FROM $TABLE_GIFTS ORDER BY pointsRequired ASC", null)
        if (cursor.moveToFirst()) {
            do {
                list.add(
                    Gift(
                        id = getColInt(cursor, "id"),
                        name = getColString(cursor, "name"),
                        description = getColString(cursor, "description"),
                        pointsRequired = getColInt(cursor, "pointsRequired"),
                        stock = getColInt(cursor, "stock"),
                        category = getColString(cursor, "category", "In logo TaskFlow"),
                        createdAt = getColLong(cursor, "createdAt")
                    )
                )
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun insertGift(gift: Gift): Long {
        val cv = ContentValues().apply {
            put("name", gift.name.trim())
            put("description", gift.description.trim())
            put("pointsRequired", gift.pointsRequired)
            put("stock", gift.stock)
            put("category", gift.category.trim().ifBlank { "In logo TaskFlow" })
            put("createdAt", System.currentTimeMillis())
        }
        return writableDatabase.insert(TABLE_GIFTS, null, cv)
    }

    fun updateGift(gift: Gift): Boolean {
        val cv = ContentValues().apply {
            put("name", gift.name.trim())
            put("description", gift.description.trim())
            put("pointsRequired", gift.pointsRequired)
            put("stock", gift.stock)
            put("category", gift.category.trim().ifBlank { "In logo TaskFlow" })
        }
        return writableDatabase.update(TABLE_GIFTS, cv, "id=?", arrayOf(gift.id.toString())) > 0
    }

    fun deleteGift(giftId: Int): Boolean {
        return writableDatabase.delete(TABLE_GIFTS, "id=?", arrayOf(giftId.toString())) > 0
    }

    fun redeemGift(userEmail: String, giftId: Int, monthYear: String = getCurrentMonthYear()): Pair<Boolean, String> {
        val normalized = userEmail.trim().lowercase()
        val gift = getAllGifts().find { it.id == giftId } ?: return false to "Quà tặng không tồn tại"
        if (gift.stock <= 0) return false to "Quà tặng này đã hết hàng!"
        val userPts = getUserTotalPoints(normalized)
        if (userPts < gift.pointsRequired) {
            return false to "Bạn cần ${gift.pointsRequired} điểm (hiện có $userPts điểm)"
        }

        val db = writableDatabase
        db.beginTransaction()
        try {
            val giftCv = ContentValues().apply { put("stock", gift.stock - 1) }
            db.update(TABLE_GIFTS, giftCv, "id=?", arrayOf(giftId.toString()))

            val redeemCv = ContentValues().apply {
                put("userEmail", normalized)
                put("giftId", gift.id)
                put("giftName", gift.name)
                put("pointsSpent", gift.pointsRequired)
                put("monthYear", monthYear)
                put("status", "pending")
                put("createdAt", System.currentTimeMillis())
            }
            db.insert(TABLE_GIFT_REDEMPTIONS, null, redeemCv)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        addPointTransaction(
            userEmail = normalized,
            points = -gift.pointsRequired,
            source = "redeem",
            description = "Đổi quà: ${gift.name}",
            monthYear = monthYear
        )
        return true to "Đổi quà thành công! Admin sẽ trao ${gift.name} cho bạn."
    }

    fun awardMonthlyGiftToUser(userEmail: String, giftId: Int, monthYear: String): Pair<Boolean, String> {
        val normalized = userEmail.trim().lowercase()
        val gift = getAllGifts().find { it.id == giftId } ?: return false to "Quà tặng không tồn tại"
        if (gift.stock <= 0) return false to "Quà tặng này đã hết hàng!"

        val db = writableDatabase
        db.beginTransaction()
        try {
            val giftCv = ContentValues().apply { put("stock", gift.stock - 1) }
            db.update(TABLE_GIFTS, giftCv, "id=?", arrayOf(giftId.toString()))

            val redeemCv = ContentValues().apply {
                put("userEmail", normalized)
                put("giftId", gift.id)
                put("giftName", gift.name)
                put("pointsSpent", 0)
                put("monthYear", monthYear)
                put("status", "delivered")
                put("createdAt", System.currentTimeMillis())
            }
            db.insert(TABLE_GIFT_REDEMPTIONS, null, redeemCv)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return true to "Đã trao tặng ${gift.name} cho $normalized (Top tháng $monthYear)!"
    }

    fun getAllRedemptions(filterEmail: String? = null): List<GiftRedemption> {
        val list = mutableListOf<GiftRedemption>()
        val where = if (!filterEmail.isNullOrBlank()) "WHERE r.userEmail = ?" else ""
        val args = if (!filterEmail.isNullOrBlank()) arrayOf(filterEmail.trim().lowercase()) else null
        val query = """
            SELECT r.id, r.userEmail, COALESCE(u.$COLUMN_USER_NAME, r.userEmail), r.giftId, r.giftName,
                   r.pointsSpent, r.monthYear, r.status, r.createdAt
            FROM $TABLE_GIFT_REDEMPTIONS r
            LEFT JOIN $TABLE_USERS u ON r.userEmail = u.$COLUMN_USER_EMAIL
            $where
            ORDER BY r.createdAt DESC
        """.trimIndent()
        val cursor = readableDatabase.rawQuery(query, args)
        if (cursor.moveToFirst()) {
            do {
                list.add(
                    GiftRedemption(
                        id = cursor.getInt(0),
                        userEmail = cursor.getString(1) ?: "",
                        userName = cursor.getString(2) ?: "",
                        giftId = cursor.getInt(3),
                        giftName = cursor.getString(4) ?: "",
                        pointsSpent = cursor.getInt(5),
                        monthYear = cursor.getString(6) ?: "",
                        status = cursor.getString(7) ?: "pending",
                        createdAt = cursor.getLong(8)
                    )
                )
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun markRedemptionDelivered(redemptionId: Int): Boolean {
        val cv = ContentValues().apply { put("status", "delivered") }
        return writableDatabase.update(TABLE_GIFT_REDEMPTIONS, cv, "id=?", arrayOf(redemptionId.toString())) > 0
    }
}
