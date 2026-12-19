package com.jarvis.ai.data.prefs

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jarvis.ai.voice.tts.VoiceProfiles

/**
 * Local settings store. Plain switches only (no secrets).
 * Sensitive values such as the app token live in SecureConfig instead.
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

    /** Natural voice (ElevenLabs Indian voices through the Worker). Falls back to phone TTS. */
    var naturalVoice: Boolean by mutableStateOf(prefs.getBoolean(KEY_NATURAL_VOICE, true))
        private set

    /** Speak a short "Ji Sir" when the wake word is heard. */
    var wakeReply: Boolean by mutableStateOf(prefs.getBoolean(KEY_WAKE_REPLY, true))
        private set

    /** Voice preset: indian_male (default), indian_female, hinglish or hindi. */
    var voicePreset: String by mutableStateOf(
        prefs.getString(KEY_VOICE_PRESET, VoiceProfiles.defaultKey) ?: VoiceProfiles.defaultKey,
    )
        private set

    /** Speaking speed, 0.7 to 1.3 (1.0 is normal). */
    var voiceSpeed: Float by mutableStateOf(prefs.getFloat(KEY_VOICE_SPEED, 1.0f))
        private set

    /** Voice pitch, 0.8 to 1.2 (1.0 is normal). */
    var voicePitch: Float by mutableStateOf(prefs.getFloat(KEY_VOICE_PITCH, 1.0f))
        private set

    /** Voice volume, 0.0 to 1.0. */
    var voiceVolume: Float by mutableStateOf(prefs.getFloat(KEY_VOICE_VOLUME, 1.0f))
        private set

    /** After JARVIS finishes speaking, listen again automatically. */
    var continuousMode: Boolean by mutableStateOf(prefs.getBoolean(KEY_CONTINUOUS, false))
        private set

    /** Microphone mute. When true, the mic and wake word stay off. */
    var micMuted: Boolean by mutableStateOf(prefs.getBoolean(KEY_MIC_MUTED, false))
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

    fun updateNaturalVoice(value: Boolean) {
        naturalVoice = value
        prefs.edit().putBoolean(KEY_NATURAL_VOICE, value).apply()
    }

    fun updateWakeReply(value: Boolean) {
        wakeReply = value
        prefs.edit().putBoolean(KEY_WAKE_REPLY, value).apply()
    }

    fun updateVoicePreset(value: String) {
        voicePreset = value
        prefs.edit().putString(KEY_VOICE_PRESET, value).apply()
    }

    fun updateVoiceSpeed(value: Float) {
        voiceSpeed = value.coerceIn(0.7f, 1.3f)
        prefs.edit().putFloat(KEY_VOICE_SPEED, voiceSpeed).apply()
    }

    fun updateVoicePitch(value: Float) {
        voicePitch = value.coerceIn(0.8f, 1.2f)
        prefs.edit().putFloat(KEY_VOICE_PITCH, voicePitch).apply()
    }

    fun updateVoiceVolume(value: Float) {
        voiceVolume = value.coerceIn(0f, 1f)
        prefs.edit().putFloat(KEY_VOICE_VOLUME, voiceVolume).apply()
    }

    fun updateContinuousMode(value: Boolean) {
        continuousMode = value
        prefs.edit().putBoolean(KEY_CONTINUOUS, value).apply()
    }

    fun updateMicMuted(value: Boolean) {
        micMuted = value
        prefs.edit().putBoolean(KEY_MIC_MUTED, value).apply()
    }

    private companion object {
        const val KEY_LANGUAGE = "language"
        const val KEY_VOICE = "voice_replies"
        const val KEY_SAVE_HISTORY = "save_history"
        const val KEY_REQUIRE_LOCK = "require_lock"
        const val KEY_WAKE_WORD = "wake_word"
        const val KEY_NATURAL_VOICE = "natural_voice"
        const val KEY_WAKE_REPLY = "wake_reply"
        const val KEY_VOICE_PRESET = "voice_preset"
        const val KEY_VOICE_SPEED = "voice_speed"
        const val KEY_VOICE_PITCH = "voice_pitch"
        const val KEY_VOICE_VOLUME = "voice_volume"
        const val KEY_CONTINUOUS = "continuous_mode"
        const val KEY_MIC_MUTED = "mic_muted"
    }
}
