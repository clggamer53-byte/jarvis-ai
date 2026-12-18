package com.jarvis.ai.voice.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.jarvis.ai.data.prefs.AppPrefs
import com.jarvis.ai.data.remote.ClaudeProxyClient
import com.jarvis.ai.data.secure.SecureConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * The mouth of JARVIS.
 *
 * 1. Natural voice: asks our proxy for ElevenLabs speech (when configured and
 *    switched on in Settings) and plays the returned audio.
 * 2. Fallback: the phone's own Google text-to-speech voice in Hindi or English.
 */
class TtsManager(
    context: Context,
    private val prefs: AppPrefs,
    private val config: SecureConfig,
    private val client: ClaudeProxyClient,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var ready = false
    private var tts: TextToSpeech? = null
    private var player: MediaPlayer? = null
    private var speakJob: Job? = null
    private var utteranceCounter = 0

    var usingNaturalVoice: Boolean = false
        private set

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}

                    override fun onDone(utteranceId: String?) {
                        // Completion is dispatched from the callback stored per speak call.
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {}
                })
            }
        }
    }

    fun isDeviceTtsReady(): Boolean = ready

    /**
     * Speaks [text]. [onDone] runs once when speaking ends or is stopped.
     */
    fun speak(text: String, onDone: (() -> Unit)? = null) {
        val clean = cleanForSpeech(text)
        if (clean.isEmpty()) {
            onDone?.invoke()
            return
        }
        speakJob?.cancel()
        stopPlaybackOnly()
        lastSpokenText = clean
        speakJob = scope.launch {
            val natural = prefs.naturalVoice && prefs.voiceReplies && config.isConfigured
            if (natural) {
                val bytes = client.synthesizeSpeech(clean.take(1200))
                if (bytes != null && bytes.isNotEmpty()) {
                    usingNaturalVoice = true
                    playMp3(bytes, onDone)
                    return@launch
                }
            }
            usingNaturalVoice = false
            deviceSpeak(clean, onDone)
        }
    }

    fun stop() {
        speakJob?.cancel()
        stopPlaybackOnly()
        try {
            tts?.stop()
        } catch (_: Exception) {
            // Ignore.
        }
    }

    fun destroy() {
        stop()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
            // Ignore.
        }
    }

    private fun stopPlaybackOnly() {
        try {
            player?.stop()
        } catch (_: Exception) {
            // Ignore.
        }
        try {
            player?.release()
        } catch (_: Exception) {
            // Ignore.
        }
        player = null
    }

    private suspend fun playMp3(bytes: ByteArray, onDone: (() -> Unit)?) {
        try {
            val file = File(appContext.cacheDir, "jarvis_voice.mp3")
            file.writeBytes(bytes)
            val mp = MediaPlayer()
            player = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener {
                stopPlaybackOnly()
                onDone?.invoke()
            }
            mp.setOnErrorListener { _, _, _ ->
                stopPlaybackOnly()
                fallbackToDevice(file, onDone)
                true
            }
            mp.prepare()
            mp.start()
        } catch (_: Exception) {
            // Natural voice failed while playing: use the phone voice instead.
            val text = lastSpokenText
            if (text.isNotEmpty()) deviceSpeak(text, onDone) else onDone?.invoke()
        }
    }

    private var lastSpokenText: String = ""

    private fun fallbackToDevice(file: File, onDone: (() -> Unit)?) {
        val text = lastSpokenText
        try {
            file.delete()
        } catch (_: Exception) {
            // Ignore.
        }
        if (text.isNotEmpty()) scope.launch { deviceSpeak(text, onDone) } else onDone?.invoke()
    }

    private fun deviceSpeak(text: String, onDone: (() -> Unit)?) {
        lastSpokenText = text
        val engine = tts
        if (engine == null || !ready) {
            onDone?.invoke()
            return
        }
        val locale = pickLocale(text)
        try {
            engine.language = locale
            pickVoice(engine, locale)?.let { engine.voice = it }
        } catch (_: Exception) {
            // Keep the default voice.
        }
        val id = "jarvis_${++utteranceCounter}"
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}

            override fun onDone(utteranceId: String?) {
                scope.launch { onDone?.invoke() }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                scope.launch { onDone?.invoke() }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                scope.launch { onDone?.invoke() }
            }
        })
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id)
    }

    private fun pickLocale(text: String): Locale {
        return when (prefs.language) {
            "hi" -> Locale("hi", "IN")
            "en" -> Locale("en", "IN")
            else -> if (text.any { it.code in 0x0900..0x097F }) Locale("hi", "IN") else Locale("en", "IN")
        }
    }

    /** Picks the best installed voice for the locale (high quality if present). */
    private fun pickVoice(engine: TextToSpeech, locale: Locale): Voice? {
        val voices = try {
            engine.voices
        } catch (_: Exception) {
            null
        } ?: return null
        val sameLanguage = voices.filter {
            !it.isNetworkConnectionRequired &&
                it.locale.language == locale.language
        }
        val network = voices.filter {
            it.locale.language == locale.language && it.isNetworkConnectionRequired
        }
        val candidates = sameLanguage + network
        if (candidates.isEmpty()) return null
        return candidates.maxByOrNull { voice ->
            var score = voice.quality
            if (voice.locale.country == locale.country) score += 200
            if (voice.name.contains("female", true) || voice.name.contains("male", true)) score += 10
            score
        }
    }

    /** Removes markdown and symbols that sound bad when read aloud. */
    private fun cleanForSpeech(raw: String): String {
        var text = raw
        text = text.replace(Regex("```[\\s\\S]*?```"), " ")
        text = text.replace(Regex("[*_#`>|~]"), "")
        text = text.replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
        text = text.replace(Regex("https?://\\S+"), " ")
        text = text.replace(Regex("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF\\u2600-\\u27BF]"), "")
        text = text.replace(Regex("\\s+"), " ").trim()
        return text
    }
}
