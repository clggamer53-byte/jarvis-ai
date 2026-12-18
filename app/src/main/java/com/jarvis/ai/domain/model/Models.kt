package com.jarvis.ai.domain.model

/** One chat bubble. [toolNote] is a small line under the bubble that shows which tool ran. */
data class ChatMessage(
    val id: Long,
    val text: String,
    val fromUser: Boolean,
    val timeMillis: Long,
    val toolNote: String? = null,
    val isError: Boolean = false,
)

enum class TaskStatus(val label: String) {
    Running("Running"),
    Done("Done"),
    Waiting("Waiting for you"),
    Cancelled("Cancelled"),
    Failed("Failed"),
}

/** One request and what JARVIS did for it. Shown in Task History. */
data class TaskRecord(
    val id: Long,
    val title: String,
    val detail: String,
    val status: TaskStatus,
    val timeMillis: Long,
)

/** Every tool run is listed locally so the user can see what JARVIS did. */
data class AuditEntry(
    val id: Long,
    val tool: String,
    val outcome: String,
    val timeMillis: Long,
)

/** A risky tool waits for the user's tap before it runs. */
data class ConfirmRequest(
    val toolName: String,
    val title: String,
    val detail: String,
    val confirmLabel: String = "Confirm",
)
