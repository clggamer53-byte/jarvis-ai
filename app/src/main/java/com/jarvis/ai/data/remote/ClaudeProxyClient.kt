package com.jarvis.ai.data.remote

import com.jarvis.ai.data.secure.SecureConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.util.TreeMap
import java.util.concurrent.TimeUnit

/**
 * Talks to our own Cloudflare Worker (backend/claude-proxy).
 *
 * The Worker holds the Anthropic key and adds the web search tool. The phone
 * only sends the app token. No key is ever inside the APK.
 */
class ClaudeProxyClient(private val config: SecureConfig) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(150, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    data class ToolUse(val id: String, val name: String, val input: String)

    data class TurnResult(
        val text: String,
        val toolUses: List<ToolUse>,
        val stopReason: String,
        /** The assistant content blocks, ready to send back in the next round. */
        val assistantContent: JSONArray,
    )

    class ProxyException(message: String) : Exception(message)

    /** Small check used by Settings > Test connection. */
    suspend fun health(): JSONObject = withContext(Dispatchers.IO) {
        requireConfigured()
        val request = Request.Builder()
            .url("${config.proxyUrl}/health")
            .header("x-app-token", config.appToken)
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw ProxyException(errorMessage(response.code, body))
            }
            try {
                JSONObject(body)
            } catch (_: Exception) {
                throw ProxyException("Proxy sent an unexpected reply.")
            }
        }
    }

    /**
     * Sends one Claude request to the Worker and reads the Server-Sent Events stream.
     * [onTextDelta] is called on the IO thread with each new piece of answer text;
     * UI callers should post it to the main thread.
     */
    suspend fun streamChat(
        system: String,
        messages: JSONArray,
        tools: JSONArray,
        onTextDelta: (String) -> Unit,
    ): TurnResult = withContext(Dispatchers.IO) {
        requireConfigured()
        val body = JSONObject()
            .put("system", system)
            .put("messages", messages)
            .put("tools", tools)
            .toString()

        val request = Request.Builder()
            .url("${config.proxyUrl}/v1/chat")
            .header("x-app-token", config.appToken)
            .header("Accept", "text/event-stream")
            .post(body.toRequestBody(JSON_MEDIA))
            .build()

        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val text = try {
                    response.body?.string().orEmpty()
                } catch (_: Exception) {
                    ""
                }
                throw ProxyException(errorMessage(response.code, text))
            }
            val source = response.body?.source() ?: throw ProxyException("Proxy returned an empty reply.")
            readStream(source, onTextDelta)
        }
    }

    private fun readStream(
        source: okio.BufferedSource,
        onTextDelta: (String) -> Unit,
    ): TurnResult {
        val blocks = TreeMap<Int, JSONObject>()
        val partialJson = mutableMapOf<Int, StringBuilder>()
        var stopReason = "end_turn"
        var finished = false

        while (!finished) {
            val line = source.readUtf8Line() ?: break
            if (!line.startsWith("data:")) continue
            val payload = line.removePrefix("data:").trim()
            if (payload.isEmpty() || payload == "[DONE]") continue
            val json = try {
                JSONObject(payload)
            } catch (_: Exception) {
                continue
            }
            when (json.optString("type")) {
                "content_block_start" -> {
                    val index = json.optInt("index")
                    val block = json.optJSONObject("content_block") ?: continue
                    val copy = JSONObject(block.toString())
                    blocks[index] = copy
                    if (block.optString("type") == "tool_use") {
                        partialJson[index] = StringBuilder()
                    }
                }

                "content_block_delta" -> {
                    val index = json.optInt("index")
                    val delta = json.optJSONObject("delta") ?: continue
                    when (delta.optString("type")) {
                        "text_delta" -> {
                            val piece = delta.optString("text")
                            val block = blocks[index] ?: continue
                            val updated = block.optString("text") + piece
                            block.put("text", updated)
                            if (piece.isNotEmpty()) onTextDelta(piece)
                        }

                        "input_json_delta" -> {
                            partialJson[index]?.append(delta.optString("partial_json"))
                        }
                    }
                }

                "content_block_stop" -> {
                    val index = json.optInt("index")
                    val partial = partialJson.remove(index)?.toString()
                    val block = blocks[index]
                    if (block != null && block.optString("type") == "tool_use" && partial != null) {
                        if (partial.isNotBlank()) {
                            try {
                                block.put("input", JSONObject(partial))
                            } catch (_: Exception) {
                                // Keep the input from content_block_start.
                            }
                        }
                    }
                }

                "message_delta" -> {
                    val delta = json.optJSONObject("delta")
                    val reason = delta?.optString("stop_reason").orEmpty()
                    if (reason.isNotEmpty() && reason != "null") stopReason = reason
                }

                "message_stop" -> finished = true

                "error" -> {
                    val err = json.optJSONObject("error")
                    val msg = err?.optString("message")?.takeIf { it.isNotBlank() }
                        ?: "Claude returned an error."
                    throw ProxyException(msg)
                }
            }
        }

        val content = JSONArray()
        val textBuilder = StringBuilder()
        val toolUses = mutableListOf<ToolUse>()
        for (block in blocks.values) {
            content.put(block)
            when (block.optString("type")) {
                "text" -> textBuilder.append(block.optString("text"))
                "tool_use" -> {
                    toolUses += ToolUse(
                        id = block.optString("id"),
                        name = block.optString("name"),
                        input = block.optJSONObject("input")?.toString() ?: "{}",
                    )
                }
            }
        }
        return TurnResult(
            text = textBuilder.toString().trim(),
            toolUses = toolUses,
            stopReason = stopReason,
            assistantContent = content,
        )
    }

    /**
     * Asks the Worker for Indian natural speech (ElevenLabs). Returns null when not available.
     * The Worker streams the audio from ElevenLabs and keeps the API key safe.
     */
    suspend fun synthesizeSpeech(
        text: String,
        preset: String = "indian_male",
        speed: Float = 1.0f,
    ): ByteArray? = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext null
        try {
            val body = JSONObject()
                .put("text", text)
                .put("preset", preset)
                .put("speed", speed.toDouble())
                .toString()
            val request = Request.Builder()
                .url("${config.proxyUrl}/v1/tts")
                .header("x-app-token", config.appToken)
                .post(body.toRequestBody(JSON_MEDIA))
                .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val type = response.header("content-type").orEmpty()
                if (!type.startsWith("audio/")) return@withContext null
                val bytes = response.body?.bytes()
                if (bytes == null || bytes.isEmpty()) null else bytes
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun requireConfigured() {
        if (!config.isConfigured) {
            throw ProxyException(
                "Proxy not set. Open Settings and enter the proxy URL and app token.",
            )
        }
    }

    private fun errorMessage(code: Int, body: String): String {
        val fromBody = try {
            val json = JSONObject(body)
            json.optString("error").takeIf { it.isNotBlank() }
                ?: json.optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        return when {
            fromBody.isNotBlank() -> fromBody
            code == 401 || code == 403 -> "App token rejected by the proxy. Check Settings."
            code == 429 -> "Too many requests. Try again in a little while."
            code == 404 -> "Proxy URL is wrong (404). Check Settings."
            else -> "Proxy error ($code). Check the Worker logs in Cloudflare."
        }
    }

    private fun Response.codeText(): String = code.toString()

    private companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
