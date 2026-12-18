package com.jarvis.ai.features.settings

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.R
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
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.core.ui.theme.JarvisTheme
import com.jarvis.ai.data.prefs.AppPrefs

private val languages = listOf(
    "auto" to "Auto",
    "en" to "English",
    "hi" to "Hindi",
)

/** Settings screen: language, voice preference, shortcuts and app info. */
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    prefs: AppPrefs,
    onOpenPrivacy: () -> Unit,
    onOpenIntegrations: () -> Unit,
) {
    JarvisBackground(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            JarvisTopBar(title = "Settings", subtitle = "Version 0.3.0 · Phase 3 preview")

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
                                "Personal AI assistant · UI preview",
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisTextDim,
                            )
                        }
                    }
                }

                SectionTitle("GENERAL")
                GlowCard {
                    Text("Reply language", style = MaterialTheme.typography.titleMedium, color = JarvisIce)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "Used by voice from Phase 5. Auto handles Hindi, English and Hinglish.",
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
                        description = "JARVIS reads answers with the phone voice. Audio starts in Phase 5.",
                        checked = prefs.voiceReplies,
                        onCheckedChange = prefs::updateVoiceReplies,
                    )
                }

                SectionTitle("MORE")
                GlowCard {
                    NavRow(
                        icon = R.drawable.ic_shield,
                        title = "Privacy & security",
                        subtitle = "Memory, lock and wake word",
                        onClick = onOpenPrivacy,
                    )
                    CardDivider()
                    NavRow(
                        icon = R.drawable.ic_integrations,
                        title = "Integrations",
                        subtitle = "Every tool and its phase",
                        onClick = onOpenIntegrations,
                    )
                }

                SectionTitle("ABOUT")
                GlowCard {
                    InfoLine("App version", "0.3.0 (UI preview)")
                    CardDivider()
                    InfoLine("Claude brain", "Not connected · Phase 4")
                    CardDivider()
                    InfoLine("Cloud proxy", "Not configured · Phase 4")
                    CardDivider()
                    InfoLine("Voice engine", "Not connected · Phase 5")
                }

                Spacer(Modifier.height(28.dp))
            }
        }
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

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 360, heightDp = 900)
@Composable
private fun SettingsScreenPreview() {
    JarvisTheme {
        SettingsScreen(
            prefs = AppPrefs(LocalContext.current),
            onOpenPrivacy = {},
            onOpenIntegrations = {},
        )
    }
}
