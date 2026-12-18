package com.jarvis.ai.features.core

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jarvis.ai.R
import com.jarvis.ai.core.ui.components.InfoBanner
import com.jarvis.ai.core.ui.components.JarvisBackground
import com.jarvis.ai.core.ui.components.JarvisTopBar
import com.jarvis.ai.core.ui.components.PillButton
import com.jarvis.ai.core.ui.theme.JarvisBlack
import com.jarvis.ai.core.ui.theme.JarvisBlue
import com.jarvis.ai.core.ui.theme.JarvisCyan
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisPanelHigh
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.core.ui.theme.JarvisTheme
import kotlin.math.PI
import kotlin.math.sin

/**
 * AI Core screen: the glowing blue orb, a gentle voice waveform, the mic button
 * and quick questions.
 *
 * Phase 3 is the visual layer only. The mic and the quick questions are wired
 * to real voice (Phase 5) and the Claude brain (Phase 4) in later phases, so
 * the screen says clearly when a control is a preview.
 */
@Composable
fun AiCoreScreen(
    modifier: Modifier = Modifier,
    onOpenChat: (String) -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
) {
    var hint by remember { mutableStateOf<String?>(null) }

    JarvisBackground(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            JarvisTopBar(
                title = "JARVIS AI",
                subtitle = "PHASE 3 · UI PREVIEW",
                action = {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(JarvisPanelHigh)
                            .clickable(onClick = onOpenPrivacy),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_shield),
                            contentDescription = "Privacy",
                            tint = JarvisCyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(4.dp))
                Text("AI CORE", style = MaterialTheme.typography.labelSmall, color = JarvisBlue)
                Spacer(Modifier.height(6.dp))
                Text("Standby", style = MaterialTheme.typography.headlineMedium, color = JarvisIce)
                Spacer(Modifier.height(10.dp))

                VoiceOrb(modifier = Modifier.size(232.dp))

                Spacer(Modifier.height(4.dp))
                Waveform(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = hint ?: "Tap the mic to start. Voice input arrives in Phase 5.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hint == null) JarvisTextDim else JarvisCyan,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.height(40.dp),
                )

                MicButton(
                    onClick = {
                        hint = "Voice is not connected yet. It arrives in Phase 5. Use Chat to type for now."
                    },
                )
                Spacer(Modifier.height(8.dp))
                Text("TAP TO TALK", style = MaterialTheme.typography.labelSmall, color = JarvisTextDim)

                Spacer(Modifier.height(26.dp))
                Text("TRY AN ASK", style = MaterialTheme.typography.labelSmall, color = JarvisBlue)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton("Battery status", onClick = { onOpenChat("Battery status") }, modifier = Modifier.weight(1f))
                    PillButton("Open YouTube", onClick = { onOpenChat("Open YouTube") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton("WhatsApp Amit", onClick = { onOpenChat("Send WhatsApp to Amit") }, modifier = Modifier.weight(1f))
                    PillButton("My tasks", onClick = { onOpenChat("Show my tasks") }, modifier = Modifier.weight(1f))
                }

                Spacer(Modifier.height(24.dp))
                InfoBanner("This is the visual layer. The Claude brain joins in Phase 4, voice in Phase 5 and phone tools in Phase 6.")
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** The glowing blue orb: soft glow, rotating arcs and a bright core. */
@Composable
private fun VoiceOrb(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
        ),
        label = "spin",
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val u = size.minDimension / 232f

        // Soft blue glow that breathes.
        val glowRadius = (108f + 5f * pulse) * u
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    JarvisBlue.copy(alpha = 0.36f + 0.14f * pulse),
                    JarvisBlue.copy(alpha = 0.10f),
                    Color.Transparent,
                ),
                center = center,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = center,
        )

        // Faint halo ring.
        drawCircle(
            color = JarvisCyan.copy(alpha = 0.16f + 0.12f * pulse),
            radius = 86f * u,
            center = center,
            style = Stroke(width = 1.5f * u),
        )

        // Outer arcs that rotate slowly.
        rotate(degrees = spin, pivot = center) {
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(Color.Transparent, JarvisBlue, JarvisCyan, Color.Transparent),
                    center = center,
                ),
                startAngle = 0f,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = Offset(center.x - 66f * u, center.y - 66f * u),
                size = Size(132f * u, 132f * u),
                style = Stroke(width = 3f * u, cap = StrokeCap.Round),
            )
            drawArc(
                color = JarvisCyan.copy(alpha = 0.65f),
                startAngle = 180f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(center.x - 66f * u, center.y - 66f * u),
                size = Size(132f * u, 132f * u),
                style = Stroke(width = 2f * u, cap = StrokeCap.Round),
            )
            // Orbiting dot.
            drawCircle(
                color = JarvisIce,
                radius = 3.5f * u,
                center = Offset(center.x + 86f * u, center.y),
            )
        }

        // Inner counter-rotating arc.
        rotate(degrees = -spin * 0.6f, pivot = center) {
            drawArc(
                color = JarvisCyan.copy(alpha = 0.55f),
                startAngle = 30f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(center.x - 50f * u, center.y - 50f * u),
                size = Size(100f * u, 100f * u),
                style = Stroke(width = 1.5f * u, cap = StrokeCap.Round),
            )
        }

        // Main ring with a blue-to-cyan sweep.
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(JarvisBlue, JarvisCyan, JarvisBlue),
                center = center,
            ),
            radius = 56f * u,
            center = center,
            style = Stroke(width = 3f * u),
        )

        // Inner ring.
        drawCircle(
            color = JarvisCyan.copy(alpha = 0.7f),
            radius = 36f * u,
            center = center,
            style = Stroke(width = 1.5f * u),
        )

        // Bright core.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(JarvisIce, JarvisCyan, JarvisBlue),
                center = center,
                radius = 20f * u,
            ),
            radius = 17f * u + 1.5f * pulse * u,
            center = center,
        )
    }
}

/** Animated blue bars. A gentle idle wave for now; real voice levels come in Phase 5. */
@Composable
private fun Waveform(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
        ),
        label = "phase",
    )

    Canvas(modifier = modifier) {
        val bars = 33
        val step = size.width / bars
        val barWidth = step * 0.42f
        val mid = size.height / 2f
        val maxHeight = size.height * 0.9f
        val minHeight = 4.dp.toPx()

        for (i in 0 until bars) {
            val wave = (sin(phase + i * 0.55f) + 1f) / 2f
            // Taller in the middle, shorter at the two ends.
            val edge = (sin(i / (bars - 1f) * PI.toFloat()) * 0.75f + 0.25f)
            val h = (maxHeight * (0.10f + 0.55f * wave) * edge).coerceAtLeast(minHeight)
            val x = step * i + step / 2f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(JarvisCyan, JarvisBlue),
                    startY = mid - h / 2f,
                    endY = mid + h / 2f,
                ),
                topLeft = Offset(x - barWidth / 2f, mid - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

/** Round blue mic button with a soft glow behind it. */
@Composable
private fun MicButton(onClick: () -> Unit) {
    Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(JarvisBlue.copy(alpha = 0.45f), Color.Transparent),
                    center = center,
                    radius = size.minDimension / 2f,
                ),
                radius = size.minDimension / 2f,
                center = center,
            )
        }
        Box(
            modifier = Modifier
                .size(70.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(JarvisCyan, JarvisBlue)))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mic),
                contentDescription = "Start voice input",
                tint = JarvisBlack,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 360, heightDp = 900)
@Composable
private fun AiCoreScreenPreview() {
    JarvisTheme {
        AiCoreScreen()
    }
}
