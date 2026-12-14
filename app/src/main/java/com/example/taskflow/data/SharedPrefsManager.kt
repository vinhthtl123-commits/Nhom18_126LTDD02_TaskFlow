package com.example.taskflow.data

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate

class SharedPrefsManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREF_NAME = "TaskFlowPrefs"
        private const val KEY_USER_NAME = "userName"
        private const val KEY_USER_EMAIL = "userEmail"
        private const val KEY_USER_ROLE = "userRole"
        private const val KEY_USER_PHOTO_URL = "userPhotoUrl"
        private const val KEY_IS_GUEST = "isGuest"
        private const val KEY_USER_AVATAR_INDEX = "userAvatarIndex"
        private const val KEY_IS_ONBOARDING_COMPLETED = "isOnboardingCompleted"
        private const val KEY_IS_LOGGED_IN = "isLoggedIn"
        private const val KEY_THEME_MODE = "themeMode" // 0: Light, 1: Dark, 2: System
        private const val KEY_REMINDER_ENABLED = "reminderEnabled"
        private const val KEY_REMINDER_MINUTES = "reminderMinutes"
        private const val KEY_AI_ROAST_MODE = "aiRoastMode"
        private const val KEY_AI_TTS_ENABLED = "aiTtsEnabled"
        private const val KEY_SHAKE_TO_ADD = "shakeToAdd"
        private const val KEY_STREAK_COUNT = "streakCount"
        private const val KEY_LAST_STREAK_DATE = "lastStreakDate"
        private const val KEY_SELECTED_AI_PERSONA = "selectedAiPersona"
        private const val KEY_UNLOCKED_PERSONAS = "unlockedAiPersonas"

        const val PERSONA_GANGSTER = "ROAST_GANGSTER"
        const val PERSONA_STRICT_MOM = "STRICT_MOM"
        const val PERSONA_PRESSURE_BOSS = "PRESSURE_BOSS"
        const val PERSONA_SWEET_PARTNER = "SWEET_PARTNER"
        const val PERSONA_POLITE = "POLITE"

        const val THEME_LIGHT = 0
        const val THEME_DARK = 1
        const val THEME_SYSTEM = 2
    }

    fun saveUserSession(email: String, name: String, role: String = "user") {
        prefs.edit()
            .putString(KEY_USER_EMAIL, email)
            .putString(KEY_USER_NAME, name)
            .putString(KEY_USER_ROLE, role)
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .apply()
    }

    fun getUserRole(): String {
        return prefs.getString(KEY_USER_ROLE, "user") ?: "user"
    }

    fun isLoggedIn(): Boolean {
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false)
    }

    fun getLoggedInUserEmail(): String {
        return prefs.getString(KEY_USER_EMAIL, "") ?: ""
    }

    fun getEffectiveUserId(): String {
        return getLoggedInUserEmail().ifBlank { "default_user" }
    }

    fun saveUserPhotoUrl(url: String?) {
        prefs.edit().putString(KEY_USER_PHOTO_URL, url ?: "").apply()
    }

    fun getUserPhotoUrl(): String {
        return prefs.getString(KEY_USER_PHOTO_URL, "") ?: ""
    }

    fun saveIsGuest(isGuest: Boolean) {
        prefs.edit().putBoolean(KEY_IS_GUEST, isGuest).apply()
    }

    fun isGuest(): Boolean {
        return prefs.getBoolean(KEY_IS_GUEST, false)
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_USER_EMAIL)
            .remove(KEY_USER_ROLE)
            .remove(KEY_USER_PHOTO_URL)
            .remove(KEY_IS_GUEST)
            .remove(KEY_IS_LOGGED_IN)
            .remove(KEY_USER_NAME)
            .apply()
    }

    fun saveUserName(name: String) {
        prefs.edit().putString(KEY_USER_NAME, name).apply()
    }

    fun getUserName(): String? {
        return prefs.getString(KEY_USER_NAME, null)
    }

    fun getDisplayName(): String {
        val raw = getUserName()
        return if (raw.isNullOrBlank()) {
            val email = getLoggedInUserEmail()
            if (email.contains("@")) email.substringBefore("@") else "Vũ"
        } else raw
    }

    fun saveAvatarIndex(index: Int) {
        prefs.edit().putInt(KEY_USER_AVATAR_INDEX, index).apply()
    }

    fun getAvatarIndex(): Int {
        return prefs.getInt(KEY_USER_AVATAR_INDEX, 0)
    }

    fun saveIsOnboardingCompleted(isCompleted: Boolean) {
        prefs.edit().putBoolean(KEY_IS_ONBOARDING_COMPLETED, isCompleted).apply()
    }

    fun isOnboardingCompleted(): Boolean {
        return prefs.getBoolean(KEY_IS_ONBOARDING_COMPLETED, false)
    }

    fun saveThemeMode(mode: Int) {
        prefs.edit().putInt(KEY_THEME_MODE, mode).apply()
        applyTheme(mode)
    }

    fun getThemeMode(): Int {
        return prefs.getInt(KEY_THEME_MODE, THEME_LIGHT)
    }

    fun applySavedTheme() {
        applyTheme(getThemeMode())
    }

    private fun applyTheme(mode: Int) {
        when (mode) {
            THEME_LIGHT -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            THEME_DARK -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }
    }

    fun setReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDER_ENABLED, enabled).apply()
    }

    fun isReminderEnabled(): Boolean {
        return prefs.getBoolean(KEY_REMINDER_ENABLED, true)
    }

    fun setReminderMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_REMINDER_MINUTES, minutes).apply()
    }

    fun getReminderMinutes(): Int {
        return prefs.getInt(KEY_REMINDER_MINUTES, 15)
    }

    fun isAiRoastMode(): Boolean {
        return prefs.getBoolean(KEY_AI_ROAST_MODE, true)
    }

    fun setAiRoastMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AI_ROAST_MODE, enabled).apply()
    }

    fun isAiTtsEnabled(): Boolean {
        return prefs.getBoolean(KEY_AI_TTS_ENABLED, true)
    }

    fun setAiTtsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AI_TTS_ENABLED, enabled).apply()
    }

    fun isShakeToAddEnabled(): Boolean {
        return prefs.getBoolean(KEY_SHAKE_TO_ADD, true)
    }

    fun setShakeToAddEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHAKE_TO_ADD, enabled).apply()
    }

    fun getSelectedAiPersona(): String {
        val saved = prefs.getString(KEY_SELECTED_AI_PERSONA, null)
        if (!saved.isNullOrBlank()) return saved
        return if (isAiRoastMode()) PERSONA_GANGSTER else PERSONA_POLITE
    }

    fun setSelectedAiPersona(persona: String) {
        prefs.edit()
            .putString(KEY_SELECTED_AI_PERSONA, persona)
            .putBoolean(KEY_AI_ROAST_MODE, persona != PERSONA_POLITE)
            .apply()
    }

    fun getUnlockedPersonas(): MutableSet<String> {
        val raw = prefs.getString(KEY_UNLOCKED_PERSONAS, "$PERSONA_GANGSTER,$PERSONA_POLITE")
            ?: "$PERSONA_GANGSTER,$PERSONA_POLITE"
        return raw.split(",").filter { it.isNotBlank() }.toMutableSet()
    }

    fun unlockPersona(persona: String) {
        val set = getUnlockedPersonas()
        set.add(persona)
        prefs.edit().putString(KEY_UNLOCKED_PERSONAS, set.joinToString(",")).apply()
    }

    fun getStreakCount(): Int {
        return prefs.getInt(KEY_STREAK_COUNT, 1)
    }

    fun recordTaskCompletedForStreak(): Int {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val cal = java.util.Calendar.getInstance()
        val today = sdf.format(cal.time)
        cal.add(java.util.Calendar.DAY_OF_MONTH, -1)
        val yesterday = sdf.format(cal.time)

        val lastDate = prefs.getString(KEY_LAST_STREAK_DATE, "") ?: ""
        var count = prefs.getInt(KEY_STREAK_COUNT, 0)
        if (lastDate != today) {
            count = if (lastDate == yesterday) count + 1 else 1
            prefs.edit()
                .putInt(KEY_STREAK_COUNT, count)
                .putString(KEY_LAST_STREAK_DATE, today)
                .apply()
        } else if (count == 0) {
            count = 1
            prefs.edit().putInt(KEY_STREAK_COUNT, 1).apply()
        }
        return count
    }
}
