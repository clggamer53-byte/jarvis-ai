package com.jarvis.ai.data.prefs

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Small local settings store for Phase 3.
 *
 * The values are saved on this phone with SharedPreferences and survive app restarts.
 * They are plain settings only. Each switch takes effect when its feature is built
 * (voice in Phase 5, encrypted storage in Phase 4, lock screen in Phase 9).
 */
class AppPrefs(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("jarvis_prefs", Context.MODE_PRIVATE)

    /** "auto" for Hinglish, "en" for English, "hi" for Hindi. */
    var language: String by mutableStateOf(prefs.getString(KEY_LANGUAGE, "auto") ?: "auto")
        private set

    var voiceReplies: Boolean by mutableStateOf(prefs.getBoolean(KEY_VOICE, true))
        private set

    var saveHistory: Boolean by mutableStateOf(prefs.getBoolean(KEY_SAVE_HISTORY, true))
        private set

    var requireLock: Boolean by mutableStateOf(prefs.getBoolean(KEY_REQUIRE_LOCK, false))
        private set

    var wakeWord: Boolean by mutableStateOf(prefs.getBoolean(KEY_WAKE_WORD, false))
        private set

    fun updateLanguage(value: String) {
        language = value
        prefs.edit().putString(KEY_LANGUAGE, value).apply()
    }

    fun updateVoiceReplies(value: Boolean) {
        voiceReplies = value
        prefs.edit().putBoolean(KEY_VOICE, value).apply()
    }

    fun updateSaveHistory(value: Boolean) {
        saveHistory = value
        prefs.edit().putBoolean(KEY_SAVE_HISTORY, value).apply()
    }

    fun updateRequireLock(value: Boolean) {
        requireLock = value
        prefs.edit().putBoolean(KEY_REQUIRE_LOCK, value).apply()
    }

    fun updateWakeWord(value: Boolean) {
        wakeWord = value
        prefs.edit().putBoolean(KEY_WAKE_WORD, value).apply()
    }

    private companion object {
        const val KEY_LANGUAGE = "language"
        const val KEY_VOICE = "voice_replies"
        const val KEY_SAVE_HISTORY = "save_history"
        const val KEY_REQUIRE_LOCK = "require_lock"
        const val KEY_WAKE_WORD = "wake_word"
    }
}
