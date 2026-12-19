package com.jarvis.ai.voice.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jarvis.ai.data.prefs.AppPrefs
import com.jarvis.ai.data.remote.ClaudeProxyClient
import com.jarvis.ai.data.secure.SecureConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

/**
 * The mouth of JARVIS.
 *
 * 1. Indian natural voice: asks our Worker for ElevenLabs speech in the voice
 *    preset chosen in Settings (Indian Male by default). Long replies are
 *    split into sentences: the next sentence is fetched while the current one
 *    plays, so JARVIS starts speaking sooner.
 * 2. Fallback: the phone's own text-to-speech, tuned toward an Indian English /
 *    Hindi voice. Speed, pitch and volume apply to both engines.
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
    private var lastSpokenText: String = ""

    /** True while audio is actually playing (used by the HUD). */
    var isSpeaking: Boolean by mutableStateOf(false)
        private set

    /** True when the last reply used the ElevenLabs Indian voice. */
    var usingNaturalVoice: Boolean by mutableStateOf(false)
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
     * Speaks [text]. [onDone] runs once when speaking ends, fails or is stopped.
     */
    fun speak(text: String, onDone: (() -> Unit)? = null) {
        val clean = cleanForSpeech(text)
        if (clean.isEmpty()) {
            onDone?.invoke()
            return
        }
        stopInternal()
        lastSpokenText = clean
        speakJob = scope.launch {
            val natural = prefs.naturalVoice && prefs.voiceReplies && config.isConfigured
            if (natural) {
                val spoke = try {
                    speakNatural(clean)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                if (spoke) {
                    isSpeaking = false
                    onDone?.invoke()
                    return@launch
                }
            }
            usingNaturalVoice = false
            deviceSpeak(clean, onDone)
        }
    }

    /** Preview button in Settings: speaks one sample line with the current voice settings. */
    fun previewSample(sample: String, onDone: (() -> Unit)? = null) {
        val clean = cleanForSpeech(sample)
        if (clean.isEmpty()) {
            onDone?.invoke()
            return
        }
        stopInternal()
        lastSpokenText = clean
        speakJob = scope.launch {
            // The preview always uses ElevenLabs when the Worker is set up,
            // even if "Speak replies aloud" is off.
            val natural = prefs.naturalVoice && config.isConfigured
            if (natural) {
                val spoke = try {
                    speakNatural(clean)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                if (spoke) {
                    isSpeaking = false
                    onDone?.invoke()
                    return@launch
                }
            }
            usingNaturalVoice = false
            deviceSpeak(clean, onDone)
        }
    }

    fun stop() {
        stopInternal()
        if (speakJob?.isActive != true) {
            // Nothing was running; still make sure the HUD shows idle.
            isSpeaking = false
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

    private fun stopInternal() {
        speakJob?.cancel()
        speakJob = null
        stopPlaybackOnly()
        try {
            tts?.stop()
        } catch (_: Exception) {
            // Ignore.
        }
        isSpeaking = false
    }

    private fun stopPlaybackOnly() {
        val mp = player
        player = null
        if (mp != null) {
            try {
                mp.setOnCompletionListener(null)
                mp.setOnErrorListener(null)
                mp.stop()
            } catch (_: Exception) {
                // Already stopped.
            }
            try {
                mp.release()
            } catch (_: Exception) {
                // Ignore.
            }
        }
    }

    // ---------- ElevenLabs Indian voice (through the Worker) ----------

    /** Returns true when JARVIS spoke all chunks with the natural voice. */
    private suspend fun speakNatural(text: String): Boolean {
        val chunks = splitForSpeech(text)
        if (chunks.isEmpty()) return false
        val preset = prefs.voicePreset
        val speed = prefs.voiceSpeed
        return coroutineScope {
            var next: Deferred<ByteArray?>? = async(Dispatchers.IO) {
                client.synthesizeSpeech(chunks[0], preset, speed)
            }
            var spokeAny = false
            for (index in chunks.indices) {
                if (!isActive) return@coroutineScope spokeAny
                val bytes = next?.await()
                if (bytes == null || bytes.isEmpty()) {
                    // First sentence failed: use the phone voice for the whole reply.
                    if (index == 0) return@coroutineScope false
                    break
                }
                // Fetch the next sentence while this one is playing.
                next = if (index + 1 < chunks.size) {
                    val following = chunks[index + 1]
                    async(Dispatchers.IO) { client.synthesizeSpeech(following, preset, speed) }
                } else {
                    null
                }
                usingNaturalVoice = true
                isSpeaking = true
                val ok = playBytes(bytes)
                spokeAny = true
                if (!ok) break
            }
            isSpeaking = false
            spokeAny
        }
    }

    private suspend fun playBytes(bytes: ByteArray): Boolean {
        val file = File(appContext.cacheDir, "jarvis_voice_${++utteranceCounter % 3}.mp3")
        return try {
            file.writeBytes(bytes)
            suspendCancellableCoroutine<Boolean> { cont ->
                val mp = MediaPlayer()
                player = mp
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                var finished = false
                fun finish(result: Boolean) {
                    if (finished) return
                    finished = true
                    if (player === mp) player = null
                    try {
                        mp.release()
                    } catch (_: Exception) {
                        // Ignore.
                    }
                    if (cont.isActive) cont.resume(result)
                }
                mp.setOnCompletionListener { finish(true) }
                mp.setOnErrorListener { _, _, _ ->
                    finish(false)
                    true
                }
                try {
                    mp.setDataSource(file.absolutePath)
                    mp.prepare()
                    applyTuning(mp)
                    mp.start()
                } catch (_: Exception) {
                    finish(false)
                }
                cont.invokeOnCancellation {
                    try {
                        if (player === mp) player = null
                        mp.stop()
                    } catch (_: Exception) {
                        // Ignore.
                    }
                    try {
                        mp.release()
                    } catch (_: Exception) {
                        // Ignore.
                    }
                }
                Unit
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    /** Pitch and volume for the ElevenLabs clip. Speed is applied by the Worker. */
    private fun applyTuning(mp: MediaPlayer) {
        try {
            val volume = prefs.voiceVolume.coerceIn(0f, 1f)
            mp.setVolume(volume, volume)
        } catch (_: Exception) {
            // Ignore.
        }
        val pitch = prefs.voicePitch.coerceIn(0.8f, 1.2f)
        if (kotlin.math.abs(pitch - 1f) > 0.01f) {
            try {
                mp.playbackParams = mp.playbackParams.setPitch(pitch)
            } catch (_: Exception) {
                // Some phones do not allow pitch change; keep the original pitch.
            }
        }
    }

    /** Splits a reply into speakable sentences of at most ~220 characters. */
    private fun splitForSpeech(text: String): List<String> {
        val out = mutableListOf<String>()
        val sentences = text.split(Regex("(?<=[.!?।])\\s+"))
        val current = StringBuilder()
        for (raw in sentences) {
            val s = raw.trim()
            if (s.isEmpty()) continue
            if (s.length > MAX_CHUNK) {
                if (current.isNotEmpty()) {
                    out += current.toString()
                    current.setLength(0)
                }
                s.chunked(MAX_CHUNK).forEach { out += it }
                continue
            }
            if (current.length + s.length + 1 > MAX_CHUNK && current.isNotEmpty()) {
                out += current.toString()
                current.setLength(0)
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(s)
        }
        if (current.isNotEmpty()) out += current.toString()
        // A very long reply is cut to the first few sentences to keep JARVIS snappy.
        return out.take(MAX_CHUNKS)
    }

    // ---------- Phone fallback voice ----------

    private fun deviceSpeak(text: String, onDone: (() -> Unit)?) {
        lastSpokenText = text
        val engine = tts
        if (engine == null || !ready) {
            isSpeaking = false
            onDone?.invoke()
            return
        }
        val locale = pickLocale(text)
        try {
            engine.language = locale
            pickVoice(engine, locale, preferMale = prefs.voicePreset == "indian_male" || prefs.voicePreset == "hindi")
                ?.let { engine.voice = it }
        } catch (_: Exception) {
            // Keep the default voice.
        }
        try {
            engine.setSpeechRate(prefs.voiceSpeed.coerceIn(0.7f, 1.3f))
            engine.setPitch(prefs.voicePitch.coerceIn(0.8f, 1.2f))
        } catch (_: Exception) {
            // Ignore.
        }
        val id = "jarvis_${++utteranceCounter}"
        isSpeaking = true
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}

            override fun onDone(utteranceId: String?) {
                scope.launch {
                    isSpeaking = false
                    onDone?.invoke()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                scope.launch {
                    isSpeaking = false
                    onDone?.invoke()
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                scope.launch {
                    isSpeaking = false
                    onDone?.invoke()
                }
            }
        })
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, prefs.voiceVolume.coerceIn(0f, 1f))
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, id)
    }

    private fun pickLocale(text: String): Locale {
        return when (prefs.language) {
            "hi" -> Locale("hi", "IN")
            "en" -> Locale("en", "IN")
            else -> if (text.any { it.code in 0x0900..0x097F }) Locale("hi", "IN") else Locale("en", "IN")
        }
    }

    /** Picks the best installed voice for the locale. Prefers a male Indian voice when asked. */
    private fun pickVoice(engine: TextToSpeech, locale: Locale, preferMale: Boolean): Voice? {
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
            val name = voice.name.lowercase()
            if (preferMale) {
                if (name.contains("male") && !name.contains("female")) score += 40
                if (name.contains("female")) score -= 20
            }
            if (name.contains("in")) score += 5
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

    private companion object {
        const val MAX_CHUNK = 220
        const val MAX_CHUNKS = 6
    }
}
