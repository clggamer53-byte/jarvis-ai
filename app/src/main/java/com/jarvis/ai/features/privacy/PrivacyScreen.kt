package com.jarvis.ai.features.privacy

import android.Manifest
import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.jarvis.ai.core.AssistantController
import com.jarvis.ai.core.Permissions
import com.jarvis.ai.core.ui.components.CardDivider
import com.jarvis.ai.core.ui.components.GlowCard
import com.jarvis.ai.core.ui.components.InfoBanner
import com.jarvis.ai.core.ui.components.JarvisBackground
import com.jarvis.ai.core.ui.components.JarvisSwitchRow
import com.jarvis.ai.core.ui.components.JarvisTopBar
import com.jarvis.ai.core.ui.components.PillButton
import com.jarvis.ai.core.ui.components.SectionTitle
import com.jarvis.ai.core.ui.theme.JarvisCyan
import com.jarvis.ai.core.ui.theme.JarvisGreen
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisRed
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.core.util.Formats
import com.jarvis.ai.data.prefs.AppPrefs

/**
 * Privacy screen: real memory viewer and delete, protection switches that
 * actually work, the local audit log, and a full data wipe.
 */
@Composable
fun PrivacyScreen(
    modifier: Modifier = Modifier,
    controller: AssistantController,
    prefs: AppPrefs,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val store = controller.store
    var note by remember { mutableStateOf<String?>(null) }
    var wipeArmed by remember { mutableStateOf(false) }

    JarvisBackground(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            JarvisTopBar(
                title = "Privacy",
                subtitle = "Your data, your controls",
                onBack = onBack,
            )

            Column(Modifier.padding(horizontal = 20.dp)) {
                InfoBanner("Chat, tasks, memory aur audit log is phone ki encrypted file me hain (Android Keystore key se). Aap kabhi bhi kuch bhi delete kar sakte hain.")

                // ---------- Memory ----------
                SectionTitle("SAVED MEMORY")
                GlowCard {
                    Text("What JARVIS remembers", style = MaterialTheme.typography.titleMedium, color = JarvisIce)
                    Spacer(Modifier.height(4.dp))
                    if (store.memories.isEmpty()) {
                        Text(
                            "Memory khali hai. Chat me bolein \"yaad rakho ki…\" — yahan dikhega aur aap delete kar sakte hain.",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextDim,
                        )
                    } else {
                        store.memories.forEachIndexed { index, fact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = fact,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = JarvisIce,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Delete",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = JarvisRed,
                                    modifier = Modifier
                                        .clickable {
                                            store.deleteMemory(index)
                                            note = "Memory item delete ho gaya."
                                        }
                                        .padding(4.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        PillButton(text = "Delete all memory", onClick = {
                            store.clearMemories()
                            note = "Saari memory delete ho gayi."
                        })
                    }
                }

                // ---------- Protection ----------
                SectionTitle("PROTECTION")
                GlowCard {
                    JarvisSwitchRow(
                        title = "Microphone mute (emergency shutdown)",
                        description = "ON karne par microphone, voice input aur \"Hey Jarvis\" turant band ho jate hain. Koi bhi recording nahi hoti. Jab tak aap OFF na karein, JARVIS nahi sunta.",
                        checked = prefs.micMuted,
                        onCheckedChange = { muted ->
                            controller.setMicMuted(muted)
                            note = if (muted) "Microphone mute ho gaya. JARVIS ab nahi sun raha." else "Microphone wapas on hai."
                        },
                    )
                    CardDivider()
                    JarvisSwitchRow(
                        title = "App lock (fingerprint / PIN)",
                        description = "App khulne par fingerprint, face ya screen PIN maangta hai. Screenshots aur recent-apps preview bhi hide hote hain.",
                        checked = prefs.requireLock,
                        onCheckedChange = { on ->
                            prefs.updateRequireLock(on)
                            val activity = context as? Activity
                            if (on) {
                                activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                                note = "App lock ON. Agli baar app kholne par unlock maangega."
                            } else {
                                activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                                note = "App lock OFF."
                            }
                        },
                    )
                    CardDivider()
                    JarvisSwitchRow(
                        title = "Save chat history",
                        description = "OFF karne par naye chat messages sirf screen par rehte hain, phone me save nahi hote.",
                        checked = prefs.saveHistory,
                        onCheckedChange = { on ->
                            prefs.updateSaveHistory(on)
                            store.persistMessages = on
                            note = if (on) "Chat history save hogi." else "Chat history save nahi hogi."
                        },
                    )
                    CardDivider()
                    JarvisSwitchRow(
                        title = "Wake word \"Hey Jarvis\"",
                        description = "App band ho to bhi sunta hai. Permanent notification dikhti hai. Audio save nahi hota. Sirf on karne par chalta hai.",
                        checked = prefs.wakeWord,
                        onCheckedChange = { on ->
                            if (on) {
                                if (!Permissions.has(context, Manifest.permission.RECORD_AUDIO)) {
                                    Permissions.request(Manifest.permission.RECORD_AUDIO)
                                    note = "Microphone permission popup me Allow dabayein. Allow hone ke baad wake word chalu hoga."
                                } else {
                                    note = "Wake word ON. Notification me \"JARVIS is ready\" dikhega."
                                }
                                prefs.updateWakeWord(true)
                                controller.startWakeServiceIfAllowed()
                            } else {
                                prefs.updateWakeWord(false)
                                controller.stopWakeService()
                                note = "Wake word OFF. Ab microphone use nahi hoga."
                            }
                        },
                    )
                    CardDivider()
                    JarvisSwitchRow(
                        title = "Speak replies aloud",
                        description = "JARVIS apne jawab bolkar batata hai.",
                        checked = prefs.voiceReplies,
                        onCheckedChange = prefs::updateVoiceReplies,
                    )
                }

                note?.let { text ->
                    Spacer(Modifier.height(10.dp))
                    Text(text, style = MaterialTheme.typography.bodySmall, color = JarvisCyan)
                }

                // ---------- Audit log ----------
                SectionTitle("AUDIT LOG")
                GlowCard {
                    Text("What JARVIS did on this phone", style = MaterialTheme.typography.titleMedium, color = JarvisIce)
                    Spacer(Modifier.height(4.dp))
                    if (store.audit.isEmpty()) {
                        Text(
                            "Abhi koi tool nahi chala. Jab bhi JARVIS kuch karega, uska record yahan aayega.",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextDim,
                        )
                    } else {
                        store.audit.take(12).forEach { entry ->
                            Column(Modifier.padding(vertical = 5.dp)) {
                                Text(
                                    text = "${entry.tool}  ·  ${Formats.dayAndClock(entry.timeMillis)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = JarvisCyan,
                                )
                                Text(entry.outcome, style = MaterialTheme.typography.bodySmall, color = JarvisTextDim)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        PillButton(text = "Clear audit log", onClick = {
                            store.clearAudit()
                            note = "Audit log clear ho gaya."
                        })
                    }
                }

                // ---------- Wipe ----------
                SectionTitle("DELETE MY DATA")
                GlowCard {
                    Text(
                        "Delete all my data",
                        style = MaterialTheme.typography.titleMedium,
                        color = JarvisIce,
                        textDecoration = if (wipeArmed) TextDecoration.Underline else null,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Chat, tasks, memory, audit log — sab permanently delete hoga aur encryption key badal jayegi. Proxy settings (URL aur token) safe rahengi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextDim,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!wipeArmed) {
                            PillButton(text = "Delete all my data", onClick = { wipeArmed = true })
                        } else {
                            PillButton(
                                text = "Yes, delete everything",
                                onClick = {
                                    store.wipeAll()
                                    wipeArmed = false
                                    note = "Sab data delete ho gaya. Encryption key badal gayi."
                                },
                                filled = true,
                            )
                            PillButton(text = "Cancel", onClick = { wipeArmed = false })
                        }
                    }
                }

                // ---------- Never does ----------
                SectionTitle("WHAT JARVIS NEVER DOES")
                GlowCard {
                    NeverRow("It never sends a WhatsApp message without your tap.")
                    NeverRow("It never records or saves audio. Wake word sirf text sunta hai, permanent notification ke saath. Mute button se mic turant band hota hai.")
                    NeverRow("It never opens your files, contacts or microphone without permission.")
                    NeverRow("It never puts API keys inside the app. The key stays on your Cloudflare Worker.")
                    NeverRow("It never runs a call, share or upload without your Confirm tap.")
                }

                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun NeverRow(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(JarvisGreen),
        )
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = JarvisIce)
    }
}
