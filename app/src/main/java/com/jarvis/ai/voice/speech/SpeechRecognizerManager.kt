package com.jarvis.ai.voice.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Wraps Android's built-in SpeechRecognizer: partial words, the live sound
 * level for the waveform, and one final sentence. Used by the mic button.
 */
class SpeechRecognizerManager(private val context: Context) {

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    var isListening: Boolean by mutableStateOf(false)
        private set
    var partialText: String by mutableStateOf("")
        private set
    var rms: Float by mutableFloatStateOf(0f)
        private set

    private var onPartial: (String) -> Unit = {}
    private var onResult: (String) -> Unit = {}
    private var onError: (Int) -> Unit = {}

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(
        languageTag: String,
        onPartial: (String) -> Unit = {},
        onResult: (String) -> Unit,
        onError: (Int) -> Unit = {},
    ) {
        main.post {
            this.onPartial = onPartial
            this.onResult = onResult
            this.onError = onError
            partialText = ""
            rms = 0f
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onError(ERROR_NOT_AVAILABLE)
                return@post
            }
            val rec = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
                it.setRecognitionListener(listener)
                recognizer = it
            }
            try {
                rec.cancel()
            } catch (_: Exception) {
                // Not listening yet.
            }
            try {
                rec.startListening(buildIntent(languageTag))
                isListening = true
            } catch (_: Exception) {
                isListening = false
                onError(ERROR_NOT_AVAILABLE)
            }
        }
    }

    fun stop() {
        main.post {
            try {
                recognizer?.cancel()
            } catch (_: Exception) {
                // Ignore.
            }
            isListening = false
            partialText = ""
            rms = 0f
        }
    }

    fun destroy() {
        main.post {
            try {
                recognizer?.destroy()
            } catch (_: Exception) {
                // Ignore.
            }
            recognizer = null
            isListening = false
        }
    }

    private fun buildIntent(languageTag: String): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
        }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {
            rms = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
        }

        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
            isListening = false
            rms = 0f
            onError(error)
        }

        override fun onResults(results: Bundle?) {
            isListening = false
            rms = 0f
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.trim().orEmpty()
            partialText = ""
            if (text.isNotEmpty()) onResult(text)
            else onError(SpeechRecognizer.ERROR_NO_MATCH)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.trim().orEmpty()
            if (text.isNotEmpty()) {
                partialText = text
                onPartial(text)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    companion object {
        const val ERROR_NOT_AVAILABLE = -100

        /** Short, plain message for a recognizer error code. */
        fun errorMessage(code: Int): String = when (code) {
            SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Try again."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed. Allow it in Settings."
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition needs internet. Check your connection."
            SpeechRecognizer.ERROR_NO_MATCH -> "I did not catch that. Tap the mic and speak again."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "The recognizer was busy. Try again."
            SpeechRecognizer.ERROR_SERVER -> "Speech service had a problem. Try again."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I did not hear anything. Tap the mic and speak."
            ERROR_NOT_AVAILABLE -> "Speech recognition is not available on this phone. Install Google app and Speech Services, or type in Chat."
            else -> "Voice input failed (error $code). Try again or type in Chat."
        }
    }
}
