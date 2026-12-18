package com.jarvis.ai.features.integrations

import android.Manifest
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jarvis.ai.core.AssistantController
import com.jarvis.ai.core.Permissions
import com.jarvis.ai.core.ui.components.GlowCard
import com.jarvis.ai.core.ui.components.InfoBanner
import com.jarvis.ai.core.ui.components.JarvisBackground
import com.jarvis.ai.core.ui.components.JarvisTopBar
import com.jarvis.ai.core.ui.components.PillButton
import com.jarvis.ai.core.ui.components.StatusChip
import com.jarvis.ai.core.ui.theme.JarvisAmber
import com.jarvis.ai.core.ui.theme.JarvisGreen
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisRed
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.data.prefs.AppPrefs

private data class IntegrationRow(
    val name: String,
    val description: String,
    val status: String,
    val statusColor: Color,
    val actionText: String? = null,
    val onAction: (() -> Unit)? = null,
)

private fun isInstalled(context: Context, pkg: String): Boolean =
    try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: Exception) {
        false
    }

/** Integrations dashboard: the real status of every part of JARVIS on this phone. */
@Composable
fun IntegrationsScreen(
    modifier: Modifier = Modifier,
    controller: AssistantController,
    prefs: AppPrefs,
) {
    val context = LocalContext.current
    val ready = JarvisGreen
    val need = JarvisAmber
    val off = JarvisRed

    val micOk = Permissions.has(context, Manifest.permission.RECORD_AUDIO)
    val contactsOk = Permissions.has(context, Manifest.permission.READ_CONTACTS)
    val callOk = Permissions.has(context, Manifest.permission.CALL_PHONE)
    val mediaOk = Permissions.hasMediaAccess(context)
    val whatsapp = isInstalled(context, "com.whatsapp") || isInstalled(context, "com.whatsapp.w4b")
    val youtube = isInstalled(context, "com.google.android.youtube")

    val rows = listOf(
        IntegrationRow(
            name = "Claude AI brain",
            description = "Answers, plans and tool use through our private Cloudflare Worker. The Anthropic key stays on the server, never in the app.",
            status = if (controller.config.isConfigured) "Connected" else "Proxy not set",
            statusColor = if (controller.config.isConfigured) ready else need,
        ),
        IntegrationRow(
            name = "Web search",
            description = "Claude searches the live web for news, weather, prices, sports and anything fresh, and answers with the key facts.",
            status = if (controller.config.isConfigured) "Ready with Claude" else "Needs proxy",
            statusColor = if (controller.config.isConfigured) ready else need,
        ),
        IntegrationRow(
            name = "Voice input",
            description = "Android speech recognition in Hindi, English and Hinglish (en-IN handles Hinglish best).",
            status = if (micOk) "Ready" else "Mic permission needed",
            statusColor = if (micOk) ready else need,
            actionText = if (micOk) null else "Allow microphone",
            onAction = if (micOk) null else ({ Permissions.request(Manifest.permission.RECORD_AUDIO) }),
        ),
        IntegrationRow(
            name = "Spoken replies",
            description = "JARVIS answers in a natural, human-like voice (ElevenLabs through the proxy when configured). Otherwise the phone's own voice is used.",
            status = when {
                prefs.naturalVoice && controller.config.isConfigured -> "Natural voice (ElevenLabs if key set)"
                else -> "Phone voice"
            },
            statusColor = if (prefs.voiceReplies) ready else need,
        ),
        IntegrationRow(
            name = "Wake word \"Hey Jarvis\"",
            description = "Say \"Hey Jarvis\" even when the app is closed. JARVIS says \"Yes sir, boliye\", listens for one command and answers by voice. A permanent notification stays visible and no audio is saved.",
            status = when {
                !prefs.wakeWord -> "Off"
                !micOk -> "Mic permission needed"
                else -> "On"
            },
            statusColor = when {
                !prefs.wakeWord -> need
                !micOk -> need
                else -> ready
            },
            actionText = if (!micOk) "Allow microphone" else null,
            onAction = if (!micOk) ({ Permissions.request(Manifest.permission.RECORD_AUDIO) }) else null,
        ),
        IntegrationRow(
            name = "Phone tools",
            description = "Battery, date/time, open apps and websites, settings panels, camera, torch, volume, alarm, timer and notification reminders. All work without extra permissions.",
            status = "Ready",
            statusColor = ready,
        ),
        IntegrationRow(
            name = "Contacts & calls",
            description = "Finds contacts by name and starts a call only after you tap Confirm on the card. Without Call permission it opens the dialer with the number ready.",
            status = when {
                contactsOk && callOk -> "Ready (direct call)"
                contactsOk -> "Contacts ok · dialer mode"
                else -> "Contacts permission needed"
            },
            statusColor = if (contactsOk) ready else need,
            actionText = when {
                !contactsOk -> "Allow contacts"
                !callOk -> "Allow phone"
                else -> null
            },
            onAction = when {
                !contactsOk -> ({ Permissions.request(Manifest.permission.READ_CONTACTS) })
                !callOk -> ({ Permissions.request(Manifest.permission.CALL_PHONE) })
                else -> null
            },
        ),
        IntegrationRow(
            name = "WhatsApp",
            description = "Opens WhatsApp with your exact message as a draft or shares a photo/video. You always pick the chat and tap Send. Nothing is sent automatically.",
            status = when {
                !whatsapp -> "WhatsApp not installed"
                else -> "Installed · draft mode"
            },
            statusColor = if (whatsapp) ready else off,
        ),
        IntegrationRow(
            name = "Media & YouTube",
            description = "Searches your photos, videos and songs by name, shares a video to the YouTube app with a prepared title and description, and opens YouTube searches.",
            status = when {
                !mediaOk -> "Media permission needed"
                !youtube -> "YouTube app not installed"
                else -> "Ready"
            },
            statusColor = if (mediaOk && youtube) ready else need,
            actionText = if (!mediaOk) "Allow media" else null,
            onAction = if (!mediaOk) ({ Permissions.requestAll(Permissions.mediaPermissions()) }) else null,
        ),
        IntegrationRow(
            name = "Memory & privacy",
            description = "You can ask JARVIS to remember personal facts. Memory, chats, tasks and the audit log stay in an encrypted file on this phone and can be deleted from Privacy.",
            status = "Encrypted on device",
            statusColor = ready,
        ),
    )

    JarvisBackground(modifier) {
        Column(Modifier.fillMaxSize()) {
            JarvisTopBar(title = "Integrations", subtitle = "Tools and services · live status")
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    InfoBanner("Ye live status hai. Permission wali cheezein pehli baar use par ek-ek karke maangi jaati hain. Deny karne par baaki sab chalta rehta hai.")
                }
                items(rows, key = { it.name }) { item ->
                    IntegrationCard(item)
                }
            }
        }
    }
}

@Composable
private fun IntegrationCard(item: IntegrationRow) {
    GlowCard {
        Column {
            Text(item.name, style = MaterialTheme.typography.titleMedium, color = JarvisIce)
            Spacer(Modifier.height(6.dp))
            Text(item.description, style = MaterialTheme.typography.bodySmall, color = JarvisTextDim)
            Spacer(Modifier.height(12.dp))
            StatusChip(text = item.status, color = item.statusColor)
            if (item.actionText != null && item.onAction != null) {
                Spacer(Modifier.height(10.dp))
                PillButton(text = item.actionText, onClick = item.onAction)
            }
        }
    }
}
