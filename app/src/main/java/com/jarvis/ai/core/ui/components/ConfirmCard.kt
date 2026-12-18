package com.jarvis.ai.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.jarvis.ai.core.ui.theme.JarvisAmber
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisPanel
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.domain.model.ConfirmRequest

/**
 * Confirmation card for risky actions. JARVIS waits until the user taps
 * Confirm or Cancel. Nothing risky runs without this tap.
 */
@Composable
fun ConfirmCard(
    request: ConfirmRequest,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(JarvisPanel)
            .border(1.dp, JarvisAmber.copy(alpha = 0.6f), shape)
            .padding(16.dp),
    ) {
        Text("CONFIRMATION CHAHIYE", style = MaterialTheme.typography.labelSmall, color = JarvisAmber)
        Spacer(Modifier.height(8.dp))
        Text(request.title, style = MaterialTheme.typography.titleMedium, color = JarvisIce)
        Spacer(Modifier.height(6.dp))
        Text(request.detail, style = MaterialTheme.typography.bodySmall, color = JarvisTextDim)
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.weight(1f)) {
                PillButton(text = "Cancel", onClick = onCancel, modifier = Modifier.fillMaxWidth())
            }
            Box(Modifier.weight(1f)) {
                PillButton(
                    text = request.confirmLabel,
                    onClick = onConfirm,
                    modifier = Modifier.fillMaxWidth(),
                    filled = true,
                )
            }
        }
    }
}
