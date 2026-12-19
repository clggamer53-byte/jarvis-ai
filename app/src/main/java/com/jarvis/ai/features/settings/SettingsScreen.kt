package com.jarvis.ai.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.R
import com.jarvis.ai.core.AssistantController
import com.jarvis.ai.core.ui.components.CardDivider
import com.jarvis.ai.core.ui.components.GlowCard
import com.jarvis.ai.core.ui.components.JarvisBackground
import com.jarvis.ai.core.ui.components.JarvisSwitchRow
import com.jarvis.ai.core.ui.components.JarvisTopBar
import com.jarvis.ai.core.ui.components.NavRow
import com.jarvis.ai.core.ui.components.PillButton
import com.jarvis.ai.core.ui.components.SectionTitle
import com.jarvis.ai.core.ui.theme.JarvisBlack
import com.jarvis.ai.core.ui.theme.JarvisBlue
import com.jarvis.ai.core.ui.theme.JarvisCyan
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisLine
import com.jarvis.ai.core.ui.theme.JarvisPanel
import com.jarvis.ai.core.ui.theme.JarvisRed
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.data.prefs.AppPrefs
import com.jarvis.ai.voice.tts.VoiceProfiles
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val languages = listOf(
    "auto" to "Auto",
    "en" to "English",
    "hi" to "Hindi",
)

/** Settings: proxy connection (encrypted), voice, language and app info. */
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    controller: AssistantController,
    prefs: AppPrefs,
    onOpenPrivacy: () -> Unit,
    onOpenIntegrations: () -> Unit,
) {
    val config = controller.config
    var urlInput by remember { mutableStateOf(config.proxyUrl) }
    var tokenInput by remember { mutableStateOf(config.appToken) }
    var hideToken by remember { mutableStateOf(true) }
    var connectionNote by remember { mutableStateOf<String?>(null) }
    var connectionOk by remember { mutableStateOf<Boolean?>(null) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    JarvisBackground(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            JarvisTopBar(title = "Settings", subtitle = "Version 1.2.0-beta")

            Column(Modifier.padding(horizontal = 20.dp)) {
                // Profile card.
                GlowCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Brush.verticalGradient(listOf(JarvisBlue, JarvisCyan))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "J",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = JarvisBlack,
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("JARVIS AI", style = MaterialTheme.typography.titleLarge, color = JarvisIce)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                if (config.isConfigured) "Personal AI assistant · AI connected" else "Personal AI assistant · Offline brain (basic commands)",
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisTextDim,
                            )
                        }
                    }
                }

                // ---------- Connection ----------
                SectionTitle("AI CONNECTION (ENCRYPTED)")
                GlowCard {
                    Text(
                        "JARVIS ka apna AI brain Cloudflare Worker par chalta hai (Google Gemini free key ya Claude key, web search ke saath). Yahan sirf Worker ka URL aur app token daalein. Ye phone me encrypted save hote hain; AI key kabhi phone me nahi aati.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextDim,
                    )
                    Spacer(Modifier.height(12.dp))
                    SettingsField(
                        label = "Proxy URL",
                        value = urlInput,
                        placeholder = "https://jarvis-claude-proxy.xxxx.workers.dev",
                        onValueChange = { urlInput = it },
                    )
                    Spacer(Modifier.height(10.dp))
                    SettingsField(
                        label = "App token",
                        value = tokenInput,
                        placeholder = "Worker me set kiya hua APP_TOKEN",
                        onValueChange = { tokenInput = it },
                        visualTransformation = if (hideToken) PasswordVisualTransformation() else VisualTransformation.None,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (hideToken) "Tap to show token" else "Tap to hide token",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisCyan,
                        modifier = Modifier
                            .clickable { hideToken = !hideToken }
                            .padding(vertical = 6.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(
                            text = "Save",
                            filled = true,
                            onClick = {
                                val url = urlInput.trim().trimEnd('/')
                                val token = tokenInput.trim()
                                when {
                                    !url.startsWith("https://") -> {
                                        connectionOk = false
                                        connectionNote = "Proxy URL https:// se shuru hona chahiye."
                                    }

                                    token.isEmpty() -> {
                                        connectionOk = false
                                        connectionNote = "App token khali hai."
                                    }

                                    else -> {
                                        config.update(url, token)
                                        urlInput = config.proxyUrl
                                        tokenInput = config.appToken
                                        connectionOk = true
                                        connectionNote = "Save ho gaya. Settings encrypted file me hain."
                                    }
                                }
                            },
                        )
                        PillButton(
                            text = if (testing) "Testing…" else "Test connection",
                            onClick = {
                                if (testing) return@PillButton
                                if (!config.isConfigured) {
                                    connectionOk = false
                                    connectionNote = "Pehle URL aur token Save karein."
                                } else {
                                    testing = true
                                    connectionNote = null
                                    scope.launch {
                                        try {
                                            val health = controller.client.health()
                                            val provider = health.optString("provider")
                                                .replaceFirstChar { it.uppercase() }
                                                .let { if (it.isBlank() || it == "None") "" else "$it · " }
                                            val model = health.optString("model")
                                            val search = health.optString("searchEngine")
                                            val searchText = if (search.isBlank()) "Web search ready" else "Web search: $search"
                                            val tts = if (health.optBoolean("tts", false)) "Natural voice ready" else "Natural voice off (phone voice use hogi)"
                                            connectionOk = true
                                            connectionNote = "Connected. $provider$model · $searchText · $tts"
                                        } catch (e: Exception) {
                                            connectionOk = false
                                            connectionNote = e.message ?: "Connection failed."
                                        } finally {
                                            testing = false
                                        }
                                    }
                                }
                            },
                        )
                    }
                    connectionNote?.let { note ->
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (connectionOk == false) JarvisRed else JarvisCyan,
                        )
                    }
                }

                // ---------- General ----------
                SectionTitle("GENERAL")
                GlowCard {
                    Text("Reply language", style = MaterialTheme.typography.titleMedium, color = JarvisIce)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "Auto Hinglish, Hindi aur English samajhta hai aur usi me jawab deta hai. Voice input ke liye Auto/English = en-IN, Hindi = hi-IN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextDim,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        languages.forEach { (key, label) ->
                            PillButton(
                                text = label,
                                onClick = { prefs.updateLanguage(key) },
                                filled = prefs.language == key,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    CardDivider()
                    Spacer(Modifier.height(4.dp))
                    JarvisSwitchRow(
                        title = "Speak replies aloud",
                        description = "JARVIS har jawab bolkar batata hai.",
                        checked = prefs.voiceReplies,
                        onCheckedChange = prefs::updateVoiceReplies,
                    )
                    CardDivider()
                    JarvisSwitchRow(
                        title = "Natural Indian voice (ElevenLabs)",
                        description = "Worker ke through ElevenLabs ka Indian voice. Worker me ELEVENLABS_API_KEY set ho to ye best natural voice deta hai; warna phone ki voice (Indian English/Hindi) use hoti hai.",
                        checked = prefs.naturalVoice,
                        onCheckedChange = prefs::updateNaturalVoice,
                    )
                    CardDivider()
                    JarvisSwitchRow(
                        title = "Continuous conversation",
                        description = "JARVIS jawab bolne ke baad khud mic on karke aapki agli baat sunta hai. Mic mute karne par ye band rehta hai.",
                        checked = prefs.continuousMode,
                        onCheckedChange = prefs::updateContinuousMode,
                    )
                    CardDivider()
                    JarvisSwitchRow(
                        title = "Say \"Ji Sir\" on wake word",
                        description = "Jab aap \"Hey Jarvis\" bolein to pehle \"Ji Sir, boliye\" sunai deta hai, phir command sunta hai.",
                        checked = prefs.wakeReply,
                        onCheckedChange = prefs::updateWakeReply,
                    )
                }

                // ---------- Indian voice ----------
                SectionTitle("VOICE — INDIAN")
                GlowCard {
                    Text("Voice profile", style = MaterialTheme.typography.titleMedium, color = JarvisIce)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "Default Indian Male hai. Voice ElevenLabs (Worker) se aati hai; key phone me kabhi nahi aati. Phone voice fallback bhi Indian English/Hindi hai.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextDim,
                    )
                    Spacer(Modifier.height(12.dp))
                    VoiceProfiles.all.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { profile ->
                                val selected = prefs.voicePreset == profile.key
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) JarvisBlue.copy(alpha = 0.20f) else JarvisPanel)
                                        .border(1.dp, if (selected) JarvisBlue else JarvisLine, RoundedCornerShape(14.dp))
                                        .clickable { prefs.updateVoicePreset(profile.key) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = profile.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) JarvisIce else JarvisIce.copy(alpha = 0.85f),
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = if (selected) "Selected · ${profile.description}" else profile.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) JarvisCyan else JarvisTextDim,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    VoiceSlider(
                        label = "Speaking speed",
                        valueText = "${String.format("%.2f", prefs.voiceSpeed)}x",
                        value = prefs.voiceSpeed,
                        range = 0.7f..1.3f,
                        onChange = prefs::updateVoiceSpeed,
                    )
                    VoiceSlider(
                        label = "Voice pitch",
                        valueText = String.format("%.2f", prefs.voicePitch),
                        value = prefs.voicePitch,
                        range = 0.8f..1.2f,
                        onChange = prefs::updateVoicePitch,
                    )
                    VoiceSlider(
                        label = "Voice volume",
                        valueText = "${(prefs.voiceVolume * 100).roundToInt()}%",
                        value = prefs.voiceVolume,
                        range = 0.1f..1.0f,
                        onChange = prefs::updateVoiceVolume,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(
                            text = if (controller.status == com.jarvis.ai.core.AssistantStatus.Speaking) "Speaking…" else "Preview voice",
                            filled = true,
                            onClick = { controller.previewVoice() },
                        )
                        PillButton(text = "Stop", onClick = { controller.stopSpeaking() })
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Preview current profile, speed, pitch aur volume ke saath sample line bolta hai. Hindi pronunciation ke liye Voice profile me Hindi ya Hinglish chunein.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextDim,
                    )
                }

                // ---------- More ----------
                SectionTitle("MORE")
                GlowCard {
                    NavRow(
                        icon = R.drawable.ic_shield,
                        title = "Privacy & security",
                        subtitle = "Memory, app lock, wake word, audit log",
                        onClick = onOpenPrivacy,
                    )
                    CardDivider()
                    NavRow(
                        icon = R.drawable.ic_integrations,
                        title = "Integrations",
                        subtitle = "Live status of every tool",
                        onClick = onOpenIntegrations,
                    )
                }

                // ---------- About ----------
                SectionTitle("ABOUT")
                GlowCard {
                    InfoLine("App version", "1.2.0-beta")
                    CardDivider()
                    InfoLine("AI brain", if (config.isConfigured) "Connected (Worker)" else "Offline brain (basic commands)")
                    CardDivider()
                    InfoLine("AI proxy", config.proxyUrl.hostOrPath())
                    CardDivider()
                    InfoLine("Web search", if (config.isConfigured) "On (Worker web search)" else "Needs AI connection")
                    CardDivider()
                    InfoLine(
                        "Voice engine",
                        VoiceProfiles.byKey(prefs.voicePreset).label + " · " +
                            if (prefs.naturalVoice && config.isConfigured) "ElevenLabs + phone fallback" else "phone TTS",
                    )
                    CardDivider()
                    InfoLine("Wake word", if (prefs.wakeWord) "\"Hey Jarvis\" ON" else "Off")
                    CardDivider()
                    InfoLine("Storage", "AES-GCM encrypted · Keystore key")
                }

                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

private fun String.hostOrPath(): String {
    if (isBlank()) return "Not set"
    return removePrefix("https://").trimEnd('/')
}

@Composable
private fun SettingsField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val shape = RoundedCornerShape(14.dp)
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = JarvisCyan)
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(JarvisPanel)
                .border(1.dp, JarvisLine, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            if (value.isEmpty()) {
                Text(placeholder, style = MaterialTheme.typography.bodySmall, color = JarvisTextDim)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = JarvisIce),
                cursorBrush = SolidColor(JarvisCyan),
                visualTransformation = visualTransformation,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun VoiceSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = JarvisTextDim, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.bodySmall, color = JarvisCyan)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = { raw ->
                // Round to 2 decimals so the saved value stays clean.
                onChange((raw * 100f).roundToInt() / 100f)
            },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = JarvisCyan,
                activeTrackColor = JarvisBlue,
                inactiveTrackColor = JarvisLine,
            ),
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = JarvisTextDim, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = JarvisIce)
    }
}
