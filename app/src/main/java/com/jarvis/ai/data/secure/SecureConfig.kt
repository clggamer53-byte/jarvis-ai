package com.jarvis.ai.data.secure

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.io.File

/**
 * Encrypted connection settings: the Claude proxy URL and the app token.
 *
 * Both are saved in an AES-GCM encrypted file backed by the Android Keystore.
 * The Anthropic API key is never stored on the phone. Only the Worker holds it.
 */
class SecureConfig(context: Context) {
    private val file = File(context.applicationContext.filesDir, "jarvis_config.bin")

    var proxyUrl: String by mutableStateOf("")
        private set
    var appToken: String by mutableStateOf("")
        private set

    init {
        load()
    }

    val isConfigured: Boolean
        get() = proxyUrl.startsWith("https://") && appToken.isNotBlank()

    fun update(proxyUrl: String, appToken: String) {
        this.proxyUrl = proxyUrl.trim().trimEnd('/')
        this.appToken = appToken.trim()
        save()
    }

    fun clear() {
        proxyUrl = ""
        appToken = ""
        try {
            file.delete()
        } catch (_: Exception) {
            // Already gone.
        }
    }

    private fun save() {
        try {
            val json = JSONObject()
                .put("proxyUrl", proxyUrl)
                .put("appToken", appToken)
            KeystoreCrypto.writeFile(file, json.toString())
        } catch (_: Exception) {
            // Keep the values in memory even if the disk write fails.
        }
    }

    private fun load() {
        val raw = KeystoreCrypto.readFile(file) ?: return
        try {
            val json = JSONObject(raw)
            proxyUrl = json.optString("proxyUrl", "")
            appToken = json.optString("appToken", "")
        } catch (_: Exception) {
            // Corrupt file: start with empty settings.
        }
    }
}
