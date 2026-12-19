package com.jarvis.ai.core

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jarvis.ai.MainActivity
import com.jarvis.ai.data.prefs.AppPrefs
import com.jarvis.ai.data.remote.ClaudeProxyClient
import com.jarvis.ai.data.secure.SecureConfig
import com.jarvis.ai.data.store.JarvisStore
import com.jarvis.ai.domain.engine.AssistantEngine
import com.jarvis.ai.domain.engine.LocalBrain
import com.jarvis.ai.domain.engine.ToolRegistry
import com.jarvis.ai.domain.model.ConfirmRequest
import com.jarvis.ai.domain.model.TaskRecord
import com.jarvis.ai.domain.model.TaskStatus
import com.jarvis.ai.voice.speech.SpeechRecognizerManager
import com.jarvis.ai.voice.tts.TtsManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AssistantStatus {
    Idle,
    Listening,
    Thinking,
    Speaking,
    AwaitingConfirmation,
}

/**
 * The one place that connects the UI, the voice layer and the AI engine.
 * Screens read its Compose state and call its methods.
 */
class AssistantController(
    private val app: Application,
    val prefs: AppPrefs,
    val store: JarvisStore,
    val config: SecureConfig,
    val client: ClaudeProxyClient,
    val tts: TtsManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val speech = SpeechRecognizerManager(app)

    var status: AssistantStatus by mutableStateOf(AssistantStatus.Idle)
        private set

    /** Live voice words while listening, or streaming answer text while thinking. */
    var partialText: String by mutableStateOf("")
        private set

    var lastReply: String by mutableStateOf("")
        private set

    var errorText: String? by mutableStateOf(null)
        private set

    var pendingConfirmation: ConfirmRequest? by mutableStateOf(null)
        private set

    private var confirmDeferred: CompletableDeferred<Boolean>? = null
    private var speakToken = 0

    private val tools = ToolRegistry.build(app, store)

    private val engine = AssistantEngine(
        prefs = prefs,
        client = client,
        store = store,
        tools = tools,
        onTextDelta = { piece ->
            scope.launch { if (status == AssistantStatus.Thinking) partialText += piece }
        },
        onAskConfirm = { request -> askConfirm(request) },
        onPermissionNeeded = { token -> handlePermission(token) },
        localBrain = LocalBrain(tools),
    )

    fun dismissError() {
        errorText = null
    }

    // ---------- Text in ----------

    fun sendText(raw: String, speakReply: Boolean = true) {
        val text = raw.trim()
        if (text.isEmpty()) return
        if (pendingConfirmation != null) {
            errorText = "Pehle confirmation card ko Confirm ya Cancel karein."
            return
        }
        if (status == AssistantStatus.Thinking || status == AssistantStatus.AwaitingConfirmation) {
            errorText = "Main abhi pichhle request par kaam kar raha hoon."
            return
        }
        if (status == AssistantStatus.Speaking) stopSpeaking()
        errorText = null
        store.persistMessages = prefs.saveHistory
        store.addMessage(text, fromUser = true)
        val history = store.messages.dropLast(1)
        partialText = ""
        status = AssistantStatus.Thinking
        val task = store.addTask(title = text.take(80), detail = "Working on it…", status = TaskStatus.Running)

        scope.launch {
            try {
                val reply = engine.respond(text, history)
                store.persistMessages = prefs.saveHistory
                store.addMessage(reply, fromUser = false)
                lastReply = reply
                store.updateTask(task.id, TaskStatus.Done, reply.take(160))
                partialText = ""
                if (speakReply && prefs.voiceReplies) {
                    speakInternal(reply)
                } else {
                    status = AssistantStatus.Idle
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failTask(task, e.message ?: "Something went wrong.")
            }
        }
    }

    private fun failTask(task: TaskRecord, message: String) {
        errorText = message
        lastReply = message
        partialText = ""
        store.addMessage(message, fromUser = false, isError = true)
        store.updateTask(task.id, TaskStatus.Failed, message.take(160))
        status = AssistantStatus.Idle
    }

    // ---------- Voice in ----------

    fun toggleListening() {
        if (status == AssistantStatus.Listening) stopListening() else startListening()
    }

    fun startListening() {
        if (status == AssistantStatus.Thinking || status == AssistantStatus.AwaitingConfirmation) return
        if (status == AssistantStatus.Speaking) stopSpeaking()
        if (!Permissions.has(app, Manifest.permission.RECORD_AUDIO)) {
            errorText = "Microphone permission chahiye voice ke liye. Popup me Allow dabayein, phir mic ko dobara dabayein."
            Permissions.request(Manifest.permission.RECORD_AUDIO)
            return
        }
        errorText = null
        partialText = ""
        status = AssistantStatus.Listening
        speech.start(
            languageTag = languageTag(),
            onPartial = { words ->
                if (status == AssistantStatus.Listening) partialText = words
            },
            onResult = { words ->
                if (status == AssistantStatus.Listening) {
                    partialText = ""
                    status = AssistantStatus.Idle
                    sendText(words)
                }
            },
            onError = { code ->
                if (status == AssistantStatus.Listening) {
                    status = AssistantStatus.Idle
                    partialText = ""
                    errorText = SpeechRecognizerManager.errorMessage(code)
                }
            },
        )
    }

    fun stopListening() {
        speech.stop()
        if (status == AssistantStatus.Listening) {
            status = AssistantStatus.Idle
            partialText = ""
        }
    }

    private fun languageTag(): String = when (prefs.language) {
        "hi" -> "hi-IN"
        else -> "en-IN"
    }

    // ---------- Speaking out ----------

    fun speakInternal(text: String, onDone: (() -> Unit)? = null) {
        val token = ++speakToken
        status = AssistantStatus.Speaking
        tts.speak(text) {
            if (token == speakToken) {
                if (status == AssistantStatus.Speaking) status = AssistantStatus.Idle
                onDone?.invoke()
            }
        }
    }

    /** Used by the wake word service: say a short ack, then run [onDone]. */
    fun speakForWake(ack: String, onDone: () -> Unit) {
        if (ack.isNotBlank()) {
            speakInternal(ack, onDone)
        } else {
            onDone()
        }
    }

    fun stopSpeaking() {
        speakToken++
        tts.stop()
        if (status == AssistantStatus.Speaking) status = AssistantStatus.Idle
    }

    // ---------- Confirmation gate ----------

    fun confirmPending() {
        val deferred = confirmDeferred ?: return
        pendingConfirmation = null
        confirmDeferred = null
        status = AssistantStatus.Thinking
        deferred.complete(true)
    }

    fun cancelPending() {
        val deferred = confirmDeferred ?: return
        pendingConfirmation = null
        confirmDeferred = null
        status = AssistantStatus.Thinking
        deferred.complete(false)
    }

    private suspend fun askConfirm(request: ConfirmRequest): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        withContext(Dispatchers.Main) {
            confirmDeferred = deferred
            pendingConfirmation = request
            // Bring the app forward so the confirmation card is visible.
            try {
                app.startActivity(
                    Intent(app, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
                )
            } catch (_: Exception) {
                // The user can still open the app manually.
            }
            speakInternal("Sir, please confirm this action in the app.")
        }
        return deferred.await()
    }

    // ---------- Permissions ----------

    private suspend fun handlePermission(token: String): String = withContext(Dispatchers.Main) {
        val perms = when {
            token == "media" -> Permissions.mediaPermissions()
            token.contains(",") -> token.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            else -> listOf(token)
        }
        Permissions.requestAll(perms)
        val names = perms.joinToString(", ") { it.substringAfterLast('.') }
        "PERMISSION_NEEDED: The phone showed a permission popup for: $names. The action has not run yet. Tell the user in one short line to allow the permission and then ask again."
    }

    // ---------- Wake word service ----------

    fun startWakeServiceIfAllowed() {
        if (!prefs.wakeWord) return
        if (!Permissions.has(app, Manifest.permission.RECORD_AUDIO)) return
        WakeWordServiceHelper.start(app)
    }

    fun stopWakeService() {
        WakeWordServiceHelper.stop(app)
    }
}

/** Small helper kept separate so the controller does not import Service classes directly. */
object WakeWordServiceHelper {
    fun start(context: Context) {
        com.jarvis.ai.voice.wake.WakeWordService.start(context)
    }

    fun stop(context: Context) {
        com.jarvis.ai.voice.wake.WakeWordService.stop(context)
    }
}
