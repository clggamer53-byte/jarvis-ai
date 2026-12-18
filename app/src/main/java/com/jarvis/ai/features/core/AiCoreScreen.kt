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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jarvis.ai.R
import com.jarvis.ai.core.AssistantController
import com.jarvis.ai.core.AssistantStatus
import com.jarvis.ai.core.ui.components.ConfirmCard
import com.jarvis.ai.core.ui.components.InfoBanner
import com.jarvis.ai.core.ui.components.JarvisBackground
import com.jarvis.ai.core.ui.components.JarvisTopBar
import com.jarvis.ai.core.ui.components.PillButton
import com.jarvis.ai.core.ui.theme.JarvisBlack
import com.jarvis.ai.core.ui.theme.JarvisBlue
import com.jarvis.ai.core.ui.theme.JarvisCyan
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisPanelHigh
import com.jarvis.ai.core.ui.theme.JarvisRed
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.data.prefs.AppPrefs
import kotlin.math.PI
import kotlin.math.sin

/**
 * AI Core screen: the glowing orb, a waveform that follows the real microphone
 * level, the mic button, the live answer text and the confirmation card.
 */
@Composable
fun AiCoreScreen(
    modifier: Modifier = Modifier,
    controller: AssistantController,
    prefs: AppPrefs,
    onOpenPrivacy: () -> Unit = {},
) {
    val status = controller.status
    val error = controller.errorText
    val listening = status == AssistantStatus.Listening
    val level = when (status) {
        AssistantStatus.Listening -> controller.speech.rms
        AssistantStatus.Speaking -> 0.45f
        else -> 0f
    }

    val statusTitle = when (status) {
        AssistantStatus.Idle -> "Standby"
        AssistantStatus.Listening -> "Listening…"
        AssistantStatus.Thinking -> "Thinking…"
        AssistantStatus.Speaking -> "Speaking…"
        AssistantStatus.AwaitingConfirmation -> "Confirm karein"
    }

    val statusLine = when {
        error != null -> error
        status == AssistantStatus.Listening -> controller.partialText.ifEmpty { "Bolna shuru karein…" }
        status == AssistantStatus.Thinking -> controller.partialText.ifBlank { "Soch raha hoon…" }
        status == AssistantStatus.Speaking -> controller.lastReply.ifBlank { "Bol raha hoon…" }
        controller.pendingConfirmation != null -> "Neeche card me Confirm ya Cancel dabayein."
        controller.lastReply.isNotBlank() -> controller.lastReply
        else -> "Mic dabayein ya \"Hey Jarvis\" bolein. Kuch bhi poochhein ya command dijiye."
    }

    JarvisBackground(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            JarvisTopBar(
                title = "JARVIS AI",
                subtitle = if (controller.config.isConfigured) "ONLINE · v1.0.0-beta" else "PROXY SET NAHI HAI",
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
                Text(statusTitle, style = MaterialTheme.typography.headlineMedium, color = JarvisIce)
                Spacer(Modifier.height(8.dp))

                VoiceOrb(
                    modifier = Modifier.size(220.dp),
                    energy = level,
                )

                Spacer(Modifier.height(2.dp))
                Waveform(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    level = level,
                )

                Spacer(Modifier.height(10.dp))
                Text(
                    text = statusLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        error != null -> JarvisRed
                        listening -> JarvisCyan
                        else -> JarvisIce
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(118.dp)
                        .padding(horizontal = 6.dp),
                )

                controller.pendingConfirmation?.let { pending ->
                    ConfirmCard(
                        request = pending,
                        onConfirm = { controller.confirmPending() },
                        onCancel = { controller.cancelPending() },
                    )
                    Spacer(Modifier.height(14.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    MicButton(
                        listening = listening,
                        onClick = { controller.toggleListening() },
                    )
                    if (status == AssistantStatus.Speaking) {
                        Spacer(Modifier.size(12.dp))
                        PillButton(text = "Stop", onClick = { controller.stopSpeaking() })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (listening) "TAP TO STOP" else "TAP TO TALK",
                    style = MaterialTheme.typography.labelSmall,
                    color = JarvisTextDim,
                )

                Spacer(Modifier.height(22.dp))
                Text("TRY AN ASK", style = MaterialTheme.typography.labelSmall, color = JarvisBlue)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton("Battery kitni hai?", onClick = { controller.sendText("Battery kitni hai?") }, modifier = Modifier.weight(1f))
                    PillButton("Open YouTube", onClick = { controller.sendText("Open YouTube") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton("Aaj ka mausam?", onClick = { controller.sendText("Aaj ka mausam kaisa hai?") }, modifier = Modifier.weight(1f))
                    PillButton("Mere tasks", onClick = { controller.sendText("Mere tasks batao") }, modifier = Modifier.weight(1f))
                }

                Spacer(Modifier.height(22.dp))
                when {
                    !controller.config.isConfigured ->
                        InfoBanner("Claude brain abhi set nahi hai. Settings me proxy URL aur app token daalein, phir main sawal aur commands samajh paunga.")

                    prefs.wakeWord ->
                        InfoBanner("Wake word ON hai. App band ho to bhi \"Hey Jarvis\" bolne par main \"Yes sir\" bolkar sununga. Notification dikhti rahegi.")

                    else ->
                        InfoBanner("Wake word chahiye? Privacy me \"Hey Jarvis\" switch on karein. App band ho to bhi main sununga, permanent notification ke saath.")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** The glowing blue orb: breathes while idle, brighter and bigger with the voice level. */
@Composable
private fun VoiceOrb(modifier: Modifier = Modifier, energy: Float) {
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
        val e = energy.coerceIn(0f, 1f)

        val glowRadius = (106f + 5f * pulse + 16f * e) * u
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    JarvisBlue.copy(alpha = (0.34f + 0.14f * pulse + 0.24f * e).coerceAtMost(0.85f)),
                    JarvisBlue.copy(alpha = 0.10f + 0.08f * e),
                    Color.Transparent,
                ),
                center = center,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = center,
        )

        drawCircle(
            color = JarvisCyan.copy(alpha = (0.16f + 0.12f * pulse + 0.25f * e).coerceAtMost(0.8f)),
            radius = (86f + 5f * e) * u,
            center = center,
            style = Stroke(width = 1.5f * u),
        )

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
            drawCircle(
                color = JarvisIce,
                radius = 3.5f * u,
                center = Offset(center.x + 86f * u, center.y),
            )
        }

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

        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(JarvisBlue, JarvisCyan, JarvisBlue),
                center = center,
            ),
            radius = (56f + 2f * e) * u,
            center = center,
            style = Stroke(width = 3f * u),
        )

        drawCircle(
            color = JarvisCyan.copy(alpha = 0.7f),
            radius = 36f * u,
            center = center,
            style = Stroke(width = 1.5f * u),
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(JarvisIce, JarvisCyan, JarvisBlue),
                center = center,
                radius = 20f * u,
            ),
            radius = (17f + 1.5f * pulse + 6f * e) * u,
            center = center,
        )
    }
}

/** Blue bars: gentle idle wave, taller and livelier with real microphone levels. */
@Composable
private fun Waveform(modifier: Modifier = Modifier, level: Float) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
        ),
        label = "phase",
    )

    Canvas(modifier = modifier) {
        val bars = 33
        val step = size.width / bars
        val barWidth = step * 0.42f
        val mid = size.height / 2f
        val maxHeight = size.height * 0.92f
        val minHeight = 3.dp.toPx()
        val e = level.coerceIn(0f, 1f)
        val amp = 0.28f + 0.72f * e

        for (i in 0 until bars) {
            val wave = (sin(phase + i * 0.55f) + 1f) / 2f
            val edge = (sin(i / (bars - 1f) * PI.toFloat()) * 0.78f + 0.22f)
            val shape = 0.30f + 0.70f * wave
            val h = (maxHeight * (0.06f + amp * shape * edge)).coerceAtLeast(minHeight)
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
private fun MicButton(listening: Boolean, onClick: () -> Unit) {
    Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (listening) JarvisCyan else JarvisBlue).copy(alpha = 0.45f),
                        Color.Transparent,
                    ),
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
                .background(
                    if (listening) Brush.verticalGradient(listOf(JarvisIce, JarvisCyan))
                    else Brush.verticalGradient(listOf(JarvisCyan, JarvisBlue)),
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(if (listening) R.drawable.ic_check else R.drawable.ic_mic),
                contentDescription = if (listening) "Stop voice input" else "Start voice input",
                tint = JarvisBlack,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}
