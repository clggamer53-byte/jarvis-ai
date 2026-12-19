package com.jarvis.ai.domain.engine

import com.jarvis.ai.data.prefs.AppPrefs
import com.jarvis.ai.data.remote.ClaudeProxyClient
import com.jarvis.ai.data.store.JarvisStore
import com.jarvis.ai.domain.model.ChatMessage
import com.jarvis.ai.domain.model.ConfirmRequest
import com.jarvis.ai.domain.tools.JarvisTool
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

/**
 * The agent loop: the heart of JARVIS.
 *
 * Sends the conversation to the AI brain behind the Worker, runs the tools the
 * brain asks for (after the user confirms risky ones), sends the real tool
 * results back, and repeats until it gives a final answer. At most
 * [MAX_ROUNDS] tool rounds. The brain sees every tool result, so it can check
 * success and recover from errors on its own.
 */
class AssistantEngine(
    private val prefs: AppPrefs,
    private val client: ClaudeProxyClient,
    private val store: JarvisStore,
    private val tools: List<JarvisTool>,
    private val onTextDelta: (String) -> Unit,
    private val onAskConfirm: suspend (ConfirmRequest) -> Boolean,
    private val onPermissionNeeded: suspend (permissionToken: String) -> String,
    private val localBrain: LocalBrain? = null,
    private val onToolStart: (String) -> Unit = {},
    private val onToolEnd: (String, Boolean) -> Unit = { _, _ -> },
) {
    private val toolsByName = tools.associateBy { it.name }
    private val claudeTools = ToolRegistry.claudeSchemas(tools)

    /**
     * Runs one user request and returns the final spoken reply.
     * [history] is the chat before this request.
     */
    suspend fun respond(userText: String, history: List<ChatMessage>): String {
        return try {
            respondOnline(userText, history)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // No internet / no AI connection yet: the offline mini-brain answers simple commands.
            val local = try {
                localBrain?.respond(userText)
            } catch (localError: CancellationException) {
                throw localError
            } catch (_: Exception) {
                null
            }
            if (local != null) local else throw e
        }
    }

    private suspend fun respondOnline(userText: String, history: List<ChatMessage>): String {
        val messages = buildMessages(history, userText)
        val recentTasks = store.tasks.take(6).map { task ->
            val status = task.status.label
            "$status: ${task.title}" + if (task.detail.isNotBlank()) " — ${task.detail.take(90)}" else ""
        }
        val system = SystemPrompt.build(store.memories, prefs.language, SystemPrompt.nowText(), recentTasks)
        var lastText = ""

        for (round in 0 until MAX_ROUNDS) {
            val result = client.streamChat(system, messages, claudeTools) { piece ->
                onTextDelta(piece)
            }
            val text = result.text.trim()
            if (text.isNotEmpty()) lastText = text

            if (result.toolUses.isEmpty()) {
                if (result.stopReason == "pause_turn" && round < MAX_ROUNDS - 1) {
                    // The brain used a server tool (web search) and paused. Let it continue.
                    messages.put(
                        JSONObject()
                            .put("role", "assistant")
                            .put("content", result.assistantContent),
                    )
                    continue
                }
                return text.ifEmpty { lastText.ifEmpty { "I have no answer for that, Sir." } }
            }

            messages.put(
                JSONObject()
                    .put("role", "assistant")
                    .put("content", result.assistantContent),
            )

            val toolResults = JSONArray()
            for (use in result.toolUses) {
                val output = runTool(use)
                toolResults.put(
                    JSONObject()
                        .put("type", "tool_result")
                        .put("tool_use_id", use.id)
                        .put("content", output),
                )
            }
            messages.put(
                JSONObject()
                    .put("role", "user")
                    .put("content", toolResults),
            )
        }
        return lastText.ifEmpty { "I could not finish that in the allowed number of steps, Sir." }
    }

    private suspend fun runTool(use: ClaudeProxyClient.ToolUse): String {
        onToolStart(use.name)
        val tool = toolsByName[use.name]
        if (tool == null) {
            onToolEnd(use.name, false)
            return "ERROR: Unknown tool \"${use.name}\"."
        }
        val args = try {
            JSONObject(use.input.ifBlank { "{}" })
        } catch (_: Exception) {
            onToolEnd(use.name, false)
            return "ERROR: The tool input was not valid JSON."
        }
        var output: String = try {
            if (tool.risky) {
                val summary = tool.confirmSummary(args)
                when {
                    summary.startsWith("ERROR:") || summary.startsWith("PERMISSION_NEEDED:") -> summary
                    else -> {
                        val confirmed = onAskConfirm(
                            ConfirmRequest(
                                toolName = tool.name,
                                title = tool.confirmTitle(args),
                                detail = summary,
                            ),
                        )
                        if (confirmed) {
                            executeAndHandlePermission(tool, args)
                        } else {
                            "CANCELLED: The user did not confirm this action. Nothing was done."
                        }
                    }
                }
            } else {
                executeAndHandlePermission(tool, args)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "ERROR: ${e.message ?: "The tool failed."}"
        }

        onToolEnd(use.name, !isFailure(output))
        store.addAudit(tool.name, output.lineSequence().firstOrNull().orEmpty().take(150))
        return output
    }

    private fun isFailure(output: String): Boolean =
        output.startsWith("ERROR:") || output.startsWith("PERMISSION_NEEDED:") || output.startsWith("CANCELLED:")

    private suspend fun executeAndHandlePermission(tool: JarvisTool, args: JSONObject): String {
        val result = tool.execute(args)
        return if (result.startsWith("PERMISSION_NEEDED:")) {
            val token = result.removePrefix("PERMISSION_NEEDED:").trim()
            onPermissionNeeded(token)
        } else {
            result
        }
    }

    private fun buildMessages(history: List<ChatMessage>, userText: String): JSONArray {
        val messages = JSONArray()
        fun append(role: String, text: String) {
            if (text.isBlank()) return
            val last = if (messages.length() > 0) messages.optJSONObject(messages.length() - 1) else null
            if (last != null && last.optString("role") == role && last.opt("content") is String) {
                val merged = last.optString("content") + "\n\n" + text
                last.put("content", merged)
            } else {
                messages.put(JSONObject().put("role", role).put("content", text))
            }
        }

        history.filter { it.text.isNotBlank() && !it.isError }
            .takeLast(MAX_HISTORY)
            .forEach { message ->
                append(if (message.fromUser) "user" else "assistant", message.text)
            }
        append("user", userText)
        return messages
    }

    private companion object {
        const val MAX_ROUNDS = 8
        const val MAX_HISTORY = 24
    }
}
