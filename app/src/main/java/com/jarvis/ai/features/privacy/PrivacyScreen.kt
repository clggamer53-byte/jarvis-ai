package com.jarvis.ai.features.privacy

import androidx.compose.foundation.background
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.core.ui.theme.JarvisTheme
import com.jarvis.ai.data.prefs.AppPrefs

/**
 * Privacy screen: data controls, protection switches and a plain list of what
 * JARVIS never does. Switches are saved on the phone now; each protection
 * turns on when its phase is built (Phase 5 for wake word, Phase 9 for lock).
 */
@Composable
fun PrivacyScreen(
    modifier: Modifier = Modifier,
    prefs: AppPrefs,
    onBack: () -> Unit,
) {
    var memoryNote by remember { mutableStateOf<String?>(null) }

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
                InfoBanner("Preview controls. The switches save on this phone now. Each protection turns on in the phase shown next to it.")
                Spacer(Modifier.height(4.dp))

                SectionTitle("DATA & MEMORY")
                GlowCard {
                    Text("Saved memory", style = MaterialTheme.typography.titleMedium, color = JarvisIce)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Memory is empty. Claude memory tools arrive in Phase 4. Then you can view and delete what JARVIS remembers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextDim,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(
                            text = "View memory",
                            onClick = { memoryNote = "There is nothing saved yet. Memory tools arrive in Phase 4." },
                        )
                        PillButton(
                            text = "Delete all memory",
                            onClick = { memoryNote = "Nothing to delete yet. Memory tools arrive in Phase 4." },
                        )
                    }
                    memoryNote?.let { note ->
                        Spacer(Modifier.height(10.dp))
                        Text(note, style = MaterialTheme.typography.bodySmall, color = JarvisCyan)
                    }
                }

                SectionTitle("PROTECTION")
                GlowCard {
                    JarvisSwitchRow(
                        title = "Save chat history on this phone",
                        description = "Chats go into encrypted storage. Storage starts in Phase 4.",
                        checked = prefs.saveHistory,
                        onCheckedChange = prefs::updateSaveHistory,
                    )
                    CardDivider()
                    JarvisSwitchRow(
                        title = "Require fingerprint or PIN to open",
                        description = "Adds a lock screen when the app opens. Arrives in Phase 9.",
                        checked = prefs.requireLock,
                        onCheckedChange = prefs::updateRequireLock,
                    )
                    CardDivider()
                    JarvisSwitchRow(
                        title = "Wake word \"Hey Jarvis\"",
                        description = "Listens only when you turn it on. Arrives in Phase 5.",
                        checked = prefs.wakeWord,
                        onCheckedChange = prefs::updateWakeWord,
                    )
                }

                SectionTitle("WHAT JARVIS NEVER DOES")
                GlowCard {
                    NeverRow("It never sends a WhatsApp message without your tap.")
                    NeverRow("It never records audio in the background.")
                    NeverRow("It never opens your files without permission.")
                    NeverRow("It never puts API keys inside the app.")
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

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 360, heightDp = 900)
@Composable
private fun PrivacyScreenPreview() {
    JarvisTheme {
        PrivacyScreen(prefs = AppPrefs(LocalContext.current), onBack = {})
    }
}
