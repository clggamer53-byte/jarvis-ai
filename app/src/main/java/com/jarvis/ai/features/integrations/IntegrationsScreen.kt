package com.jarvis.ai.features.integrations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jarvis.ai.core.ui.components.GlowCard
import com.jarvis.ai.core.ui.components.InfoBanner
import com.jarvis.ai.core.ui.components.JarvisBackground
import com.jarvis.ai.core.ui.components.JarvisTopBar
import com.jarvis.ai.core.ui.components.StatusChip
import com.jarvis.ai.core.ui.theme.JarvisAmber
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisTheme
import com.jarvis.ai.core.ui.theme.JarvisTextDim

private data class Integration(
    val name: String,
    val description: String,
    val phase: String,
)

// Nothing is connected yet. Each card says which phase switches it on.
private val integrations = listOf(
    Integration(
        name = "Claude AI brain",
        description = "Sends your words to Claude through a private proxy. Claude then asks tools to act for you.",
        phase = "Coming in Phase 4",
    ),
    Integration(
        name = "Voice",
        description = "Speech to text and spoken replies in Hindi, English and Hinglish.",
        phase = "Coming in Phase 5",
    ),
    Integration(
        name = "Phone tools",
        description = "Battery status, torch, volume, alarms and opening apps or websites.",
        phase = "Coming in Phase 6",
    ),
    Integration(
        name = "Calls",
        description = "Starts a call only after you tap Confirm. No secret dialling.",
        phase = "Coming in Phase 6",
    ),
    Integration(
        name = "WhatsApp",
        description = "Opens WhatsApp with a ready draft. You always tap Send yourself.",
        phase = "Coming in Phase 7",
    ),
    Integration(
        name = "YouTube",
        description = "Searches YouTube and uploads videos only with your permission.",
        phase = "Coming in Phase 8",
    ),
)

/** Integrations dashboard: what JARVIS will connect to, and when. */
@Composable
fun IntegrationsScreen(modifier: Modifier = Modifier) {
    JarvisBackground(modifier) {
        Column(Modifier.fillMaxSize()) {
            JarvisTopBar(title = "Integrations", subtitle = "Tools and services")

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    InfoBanner("Dashboard preview. Nothing here is connected yet. Each card shows the phase where it switches on.")
                }
                items(integrations, key = { it.name }) { item ->
                    IntegrationCard(item)
                }
            }
        }
    }
}

@Composable
private fun IntegrationCard(item: Integration) {
    GlowCard {
        Column {
            Text(item.name, style = MaterialTheme.typography.titleMedium, color = JarvisIce)
            Spacer(Modifier.height(6.dp))
            Text(item.description, style = MaterialTheme.typography.bodySmall, color = JarvisTextDim)
            Spacer(Modifier.height(12.dp))
            StatusChip(text = item.phase, color = JarvisAmber)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 360, heightDp = 780)
@Composable
private fun IntegrationsScreenPreview() {
    JarvisTheme {
        IntegrationsScreen()
    }
}
