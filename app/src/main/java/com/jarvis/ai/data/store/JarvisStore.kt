package com.jarvis.ai.data.store

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jarvis.ai.data.secure.KeystoreCrypto
import com.jarvis.ai.domain.model.AuditEntry
import com.jarvis.ai.domain.model.ChatMessage
import com.jarvis.ai.domain.model.TaskRecord
import com.jarvis.ai.domain.model.TaskStatus
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/**
 * Encrypted local storage for chat, tasks, memory facts and the audit log.
 *
 * Everything is kept in one AES-GCM encrypted file whose key is in the Android
 * Keystore. There is no plain SQLite file or plain text on disk.
 */
class JarvisStore(context: Context) {

    private val file = File(context.applicationContext.filesDir, "jarvis_data.bin")
    private val ids = AtomicLong(System.currentTimeMillis())

    /** When false, chat messages are kept in memory only and not written to the file. */
    var persistMessages: Boolean = true

    var messages: List<ChatMessage> by mutableStateOf(emptyList())
        private set
    var tasks: List<TaskRecord> by mutableStateOf(emptyList())
        private set
    var memories: List<String> by mutableStateOf(emptyList())
        private set
    var audit: List<AuditEntry> by mutableStateOf(emptyList())
        private set

    init {
        load()
    }

    // ---------- Chat ----------

    fun addMessage(
        text: String,
        fromUser: Boolean,
        toolNote: String? = null,
        isError: Boolean = false,
    ): ChatMessage {
        val message = ChatMessage(
            id = ids.incrementAndGet(),
            text = text,
            fromUser = fromUser,
            timeMillis = System.currentTimeMillis(),
            toolNote = toolNote,
            isError = isError,
        )
        messages = (messages + message).takeLast(MAX_MESSAGES)
        save()
        return message
    }

    fun clearMessages() {
        messages = emptyList()
        save()
    }

    // ---------- Tasks ----------

    fun addTask(title: String, detail: String, status: TaskStatus): TaskRecord {
        val task = TaskRecord(
            id = ids.incrementAndGet(),
            title = title,
            detail = detail,
            status = status,
            timeMillis = System.currentTimeMillis(),
        )
        tasks = (listOf(task) + tasks).take(MAX_TASKS)
        save()
        return task
    }

    fun updateTask(id: Long, status: TaskStatus, detail: String? = null) {
        tasks = tasks.map {
            if (it.id == id) it.copy(status = status, detail = detail ?: it.detail) else it
        }
        save()
    }

    fun clearTasks() {
        tasks = emptyList()
        save()
    }

    // ---------- Memory ----------

    fun remember(fact: String) {
        val clean = fact.trim()
        if (clean.isEmpty()) return
        if (memories.any { it.equals(clean, ignoreCase = true) }) return
        memories = (memories + clean).takeLast(MAX_MEMORIES)
        save()
    }

    fun forgetMatching(query: String): Int {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return 0
        val before = memories.size
        memories = memories.filterNot { it.lowercase().contains(q) }
        save()
        return before - memories.size
    }

    fun deleteMemory(index: Int) {
        if (index !in memories.indices) return
        memories = memories.filterIndexed { i, _ -> i != index }
        save()
    }

    fun clearMemories() {
        memories = emptyList()
        save()
    }

    // ---------- Audit ----------

    fun addAudit(tool: String, outcome: String) {
        val entry = AuditEntry(
            id = ids.incrementAndGet(),
            tool = tool,
            outcome = outcome.take(160),
            timeMillis = System.currentTimeMillis(),
        )
        audit = (listOf(entry) + audit).take(MAX_AUDIT)
        save()
    }

    fun clearAudit() {
        audit = emptyList()
        save()
    }

    /** Deletes every stored item and rotates the encryption key. */
    fun wipeAll() {
        messages = emptyList()
        tasks = emptyList()
        memories = emptyList()
        audit = emptyList()
        try {
            file.delete()
        } catch (_: Exception) {
            // Ignore: the key reset below makes any leftover data unreadable.
        }
        KeystoreCrypto.resetKey()
    }

    // ---------- Persistence ----------

    private fun save() {
        try {
            val root = JSONObject()
            root.put("messages", JSONArray().apply {
                if (persistMessages) {
                    messages.forEach { m ->
                        put(
                            JSONObject()
                                .put("id", m.id)
                                .put("text", m.text)
                                .put("fromUser", m.fromUser)
                                .put("time", m.timeMillis)
                                .put("toolNote", m.toolNote ?: JSONObject.NULL)
                                .put("isError", m.isError),
                        )
                    }
                }
            })
            root.put("tasks", JSONArray().apply {
                tasks.forEach { t ->
                    put(
                        JSONObject()
                            .put("id", t.id)
                            .put("title", t.title)
                            .put("detail", t.detail)
                            .put("status", t.status.name)
                            .put("time", t.timeMillis),
                    )
                }
            })
            root.put("memories", JSONArray().apply { memories.forEach { put(it) } })
            root.put("audit", JSONArray().apply {
                audit.forEach { a ->
                    put(
                        JSONObject()
                            .put("id", a.id)
                            .put("tool", a.tool)
                            .put("outcome", a.outcome)
                            .put("time", a.timeMillis),
                    )
                }
            })
            KeystoreCrypto.writeFile(file, root.toString())
        } catch (_: Exception) {
            // Storage full or key error: keep working with in-memory data.
        }
    }

    private fun load() {
        val raw = KeystoreCrypto.readFile(file) ?: return
        try {
            val root = JSONObject(raw)
            val m = mutableListOf<ChatMessage>()
            root.optJSONArray("messages")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    m += ChatMessage(
                        id = o.optLong("id"),
                        text = o.optString("text"),
                        fromUser = o.optBoolean("fromUser"),
                        timeMillis = o.optLong("time"),
                        toolNote = if (o.isNull("toolNote")) null else o.optString("toolNote"),
                        isError = o.optBoolean("isError"),
                    )
                }
            }
            messages = m

            val t = mutableListOf<TaskRecord>()
            root.optJSONArray("tasks")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    t += TaskRecord(
                        id = o.optLong("id"),
                        title = o.optString("title"),
                        detail = o.optString("detail"),
                        status = runCatching { TaskStatus.valueOf(o.optString("status")) }
                            .getOrDefault(TaskStatus.Done),
                        timeMillis = o.optLong("time"),
                    )
                }
            }
            tasks = t

            val mem = mutableListOf<String>()
            root.optJSONArray("memories")?.let { arr ->
                for (i in 0 until arr.length()) mem += arr.optString(i)
            }
            memories = mem

            val a = mutableListOf<AuditEntry>()
            root.optJSONArray("audit")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    a += AuditEntry(
                        id = o.optLong("id"),
                        tool = o.optString("tool"),
                        outcome = o.optString("outcome"),
                        timeMillis = o.optLong("time"),
                    )
                }
            }
            audit = a
        } catch (_: Exception) {
            // Corrupt data: start fresh.
        }
    }

    private companion object {
        const val MAX_MESSAGES = 200
        const val MAX_TASKS = 100
        const val MAX_MEMORIES = 60
        const val MAX_AUDIT = 300
    }
}
