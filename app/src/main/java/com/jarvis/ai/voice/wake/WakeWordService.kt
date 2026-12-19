package com.jarvis.ai.voice.wake

import android.Manifest
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.jarvis.ai.MainActivity
import com.jarvis.ai.R
import com.jarvis.ai.core.AssistantStatus
import com.jarvis.ai.core.JarvisGraph
import com.jarvis.ai.core.Permissions
import com.jarvis.ai.platform.Notifications

/**
 * Opt-in "Hey Jarvis" listener.
 *
 * Runs ONLY while the user switches wake word on in the app. A permanent
 * notification is shown the whole time. It never records or saves audio:
 * Android's speech recognizer only returns text.
 *
 * Flow: hears "Jarvis" -> says "Ji Sir, boliye" -> listens for one command ->
 * hands the text to the assistant -> speaks the answer -> goes back to waiting.
 */
class WakeWordService : Service() {

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var mode = Mode.WAKE
    private var destroyed = false
    private var pollCount = 0
    private var errorsInRow = 0

    private enum class Mode { WAKE, COMMAND, WAIT_REPLY }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (JarvisGraph.isReady && JarvisGraph.prefs.micMuted) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Permissions.has(this, Manifest.permission.RECORD_AUDIO)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        Notifications.ensureWakeChannel(this)
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, Notifications.WAKE_CHANNEL)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentTitle("JARVIS is ready")
            .setContentText("Say \"Hey Jarvis\" to give a command")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(open)
            .build()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, NOTIF_ID, notification, type)
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        isRunning = true
        destroyed = false
        startWakeMode()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        destroyed = true
        isRunning = false
        main.removeCallbacksAndMessages(null)
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
            // Ignore.
        }
        recognizer = null
        super.onDestroy()
    }

    // ---------- Recognizer control ----------

    private fun ensureRecognizer(): SpeechRecognizer? {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return null
        var rec = recognizer
        if (rec == null) {
            rec = SpeechRecognizer.createSpeechRecognizer(this)
            rec.setRecognitionListener(listener)
            recognizer = rec
        }
        return rec
    }

    private fun recreateRecognizer() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
            // Ignore.
        }
        recognizer = null
    }

    private fun intentFor(languageTag: String): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        }

    private fun languageTag(): String = when (JarvisGraph.prefs.language) {
        "hi" -> "hi-IN"
        else -> "en-IN"
    }

    private fun startWakeMode() {
        if (destroyed) return
        mode = Mode.WAKE
        val controller = JarvisGraph.controller
        if (controller.status != AssistantStatus.Idle || JarvisGraph.prefs.micMuted) {
            main.postDelayed({ if (!destroyed && mode == Mode.WAKE) startWakeMode() }, 700)
            return
        }
        val rec = ensureRecognizer()
        if (rec == null) {
            stopSelf()
            return
        }
        try {
            rec.cancel()
        } catch (_: Exception) {
            // Ignore.
        }
        try {
            rec.startListening(intentFor(languageTag()))
        } catch (_: Exception) {
            main.postDelayed({ if (!destroyed && mode == Mode.WAKE) startWakeMode() }, 800)
        }
    }

    private fun restartWakeSoon(delayMs: Long) {
        main.postDelayed({ if (!destroyed && mode == Mode.WAKE) startWakeMode() }, delayMs)
    }

    private fun startCommandMode() {
        if (destroyed) return
        mode = Mode.COMMAND
        val rec = ensureRecognizer() ?: run {
            startWakeMode()
            return
        }
        try {
            rec.cancel()
        } catch (_: Exception) {
            // Ignore.
        }
        main.postDelayed({
            if (destroyed || mode != Mode.COMMAND) return@postDelayed
            try {
                rec.startListening(intentFor(languageTag()))
            } catch (_: Exception) {
                startWakeMode()
            }
        }, 200)
    }

    private fun onWakeDetected() {
        if (mode != Mode.WAKE) return
        mode = Mode.COMMAND
        try {
            recognizer?.cancel()
        } catch (_: Exception) {
            // Ignore.
        }
        val controller = JarvisGraph.controller
        val ack = if (JarvisGraph.prefs.wakeReply) "Ji Sir, boliye." else ""
        controller.speakForWake(ack) { startCommandMode() }
    }

    private fun onCommandHeard(text: String) {
        mode = Mode.WAIT_REPLY
        pollCount = 0
        JarvisGraph.controller.sendText(text)
        main.postDelayed(pollRunnable, 700)
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (destroyed || mode != Mode.WAIT_REPLY) return
            pollCount++
            val controller = JarvisGraph.controller
            if (controller.status == AssistantStatus.Idle && controller.pendingConfirmation == null) {
                mode = Mode.WAKE
                restartWakeSoon(500)
            } else if (pollCount > 150) {
                // Give up waiting after about a minute and listen for the wake word again.
                mode = Mode.WAKE
                restartWakeSoon(300)
            } else {
                main.postDelayed(this, 500)
            }
        }
    }

    private fun looksLikeWakeWord(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("jarvis") || lower.contains("jarvi") ||
            text.contains("जार्विस") || text.contains("जारविस") || text.contains("जार्वी")
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
            if (destroyed) return
            when (mode) {
                Mode.WAKE -> {
                    errorsInRow++
                    if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        error == SpeechRecognizer.ERROR_CLIENT ||
                        errorsInRow % 5 == 0
                    ) {
                        recreateRecognizer()
                    }
                    restartWakeSoon(if (errorsInRow % 5 == 0) 2000 else 500)
                }

                Mode.COMMAND -> {
                    // No command heard. Go back to waiting for the wake word.
                    startWakeMode()
                }

                Mode.WAIT_REPLY -> {}
            }
        }

        override fun onResults(results: Bundle?) {
            if (destroyed) return
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.trim().orEmpty()
            when (mode) {
                Mode.WAKE -> {
                    errorsInRow = 0
                    if (looksLikeWakeWord(text)) onWakeDetected() else restartWakeSoon(250)
                }

                Mode.COMMAND -> {
                    if (text.isBlank()) startWakeMode() else onCommandHeard(text)
                }

                Mode.WAIT_REPLY -> {}
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (destroyed || mode != Mode.WAKE) return
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.trim().orEmpty()
            if (text.isNotEmpty() && looksLikeWakeWord(text)) onWakeDetected()
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    companion object {
        const val ACTION_STOP = "com.jarvis.ai.action.STOP_WAKE"
        private const val NOTIF_ID = 2141

        @Volatile
        var isRunning: Boolean = false

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, WakeWordService::class.java))
            } catch (_: Exception) {
                // Android may refuse a background start; the user can toggle again from the app.
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, WakeWordService::class.java))
            } catch (_: Exception) {
                // Ignore.
            }
        }
    }
}
