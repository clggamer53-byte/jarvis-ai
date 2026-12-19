package com.jarvis.ai.features.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.R
import com.jarvis.ai.core.AssistantController
import com.jarvis.ai.core.AssistantStatus
import com.jarvis.ai.core.ProgressStep
import com.jarvis.ai.core.ui.components.ConfirmCard
import com.jarvis.ai.core.ui.components.InfoBanner
import com.jarvis.ai.core.ui.components.JarvisBackground
import com.jarvis.ai.core.ui.components.JarvisTopBar
import com.jarvis.ai.core.ui.components.PillButton
import com.jarvis.ai.core.ui.theme.JarvisAmber
import com.jarvis.ai.core.ui.theme.JarvisBlack
import com.jarvis.ai.core.ui.theme.JarvisBlue
import com.jarvis.ai.core.ui.theme.JarvisCyan
import com.jarvis.ai.core.ui.theme.JarvisGreen
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisLine
import com.jarvis.ai.core.ui.theme.JarvisPanel
import com.jarvis.ai.core.ui.theme.JarvisPanelHigh
import com.jarvis.ai.core.ui.theme.JarvisRed
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.data.prefs.AppPrefs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Version shown in the HUD header. */
private const val HUD_VERSION = "v1.2.0"

/**
 * AI Core screen: the Iron Man style HUD.
 * Rotating holographic rings around a glowing blue core, a live voice
 * waveform, task steps, system dashboard (battery, link, voice engine),
 * microphone mute button and the confirmation card.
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
    val speaking = status == AssistantStatus.Speaking
    val thinking = status == AssistantStatus.Thinking
    val muted = prefs.micMuted
    val online = controller.config.isConfigured
    val battery = rememberBatteryLevel()

    // Animated pulse for speaking and thinking. Listening uses real microphone level.
    val transition = rememberInfiniteTransition(label = "hud")
    val speakPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "speakPulse",
    )
    val scan by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 2600, easing = LinearEasing)),
        label = "scan",
    )

    val level = when (status) {
        AssistantStatus.Listening -> controller.speech.rms.coerceIn(0.08f, 1f)
        AssistantStatus.Speaking -> 0.45f + 0.45f * speakPulse
        AssistantStatus.Thinking -> 0.25f + 0.25f * speakPulse
        else -> 0f
    }

    val statusTitle = when {
        muted && status == AssistantStatus.Idle -> "MIC MUTED"
        status == AssistantStatus.Idle -> "STANDBY"
        status == AssistantStatus.Listening -> "LISTENING"
        status == AssistantStatus.Thinking -> "PROCESSING"
        status == AssistantStatus.Speaking -> "SPEAKING"
        status == AssistantStatus.AwaitingConfirmation -> "CONFIRM ACTION"
        else -> "STANDBY"
    }

    val statusLine = when {
        error != null -> error
        muted && status == AssistantStatus.Idle -> "Microphone band hai, Sir. Unmute dabakar wapas baat karein."
        status == AssistantStatus.Listening -> controller.partialText.ifEmpty { "Bolna shuru karein, Sir…" }
        status == AssistantStatus.Thinking -> controller.partialText.ifBlank { "Soch raha hoon, Sir…" }
        status == AssistantStatus.Speaking -> controller.lastReply.ifBlank { "Bol raha hoon, Sir…" }
        controller.pendingConfirmation != null -> "Neeche card me Confirm ya Cancel dabayein."
        controller.lastReply.isNotBlank() -> controller.lastReply
        else -> "Mic dabayein ya \"Hey Jarvis\" bolein. Kuch bhi poochhein ya command dijiye."
    }

    val voiceEngine = when {
        muted -> "MUTED"
        prefs.naturalVoice && online -> "ELEVENLABS"
        else -> "NATIVE"
    }

    JarvisBackground(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            JarvisTopBar(
                title = "JARVIS AI",
                subtitle = if (online) "ONLINE · $HUD_VERSION" else "OFFLINE · $HUD_VERSION",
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
                // ---------- System dashboard ----------
                HudDashboard(
                    battery = battery,
                    online = online,
                    voiceEngine = voiceEngine,
                    wakeOn = prefs.wakeWord && !muted,
                )
                Spacer(Modifier.height(12.dp))

                Text("AI CORE", style = MaterialTheme.typography.labelSmall, color = JarvisBlue)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = statusTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = when {
                        muted && status == AssistantStatus.Idle -> JarvisRed
                        listening -> JarvisCyan
                        speaking -> JarvisIce
                        else -> JarvisIce
                    },
                )
                Spacer(Modifier.height(4.dp))

                // ---------- Holographic core ----------
                Box(
                    modifier = Modifier.size(268.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    HolographicCore(
                        modifier = Modifier.fillMaxSize(),
                        energy = level,
                        status = status,
                        scan = scan,
                        muted = muted,
                    )
                }

                Spacer(Modifier.height(4.dp))
                Waveform(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    level = level,
                    spoken = speaking,
                    listening = listening,
                    muted = muted,
                )

                Spacer(Modifier.height(8.dp))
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
                        .height(112.dp)
                        .padding(horizontal = 6.dp),
                )

                // ---------- Task execution steps ----------
                if (controller.steps.isNotEmpty()) {
                    StepsPanel(controller.steps)
                    Spacer(Modifier.height(12.dp))
                }

                controller.pendingConfirmation?.let { pending ->
                    ConfirmCard(
                        request = pending,
                        onConfirm = { controller.confirmPending() },
                        onCancel = { controller.cancelPending() },
                    )
                    Spacer(Modifier.height(14.dp))
                }

                // ---------- Controls ----------
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    MicButton(
                        listening = listening,
                        muted = muted,
                        speaking = speaking,
                        onClick = { controller.toggleListening() },
                    )
                    Spacer(Modifier.width(14.dp))
                    MuteButton(
                        muted = muted,
                        onClick = { controller.setMicMuted(!muted) },
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = when {
                            muted -> "MIC MUTED · TAP RED BUTTON TO UNMUTE"
                            listening -> "TAP TO STOP"
                            speaking -> "TAP MIC TO INTERRUPT"
                            else -> "TAP TO TALK"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (muted) JarvisRed else JarvisTextDim,
                    )
                    if (speaking) {
                        Spacer(Modifier.width(10.dp))
                        PillButton(text = "Stop", onClick = { controller.stopSpeaking() })
                    }
                }

                Spacer(Modifier.height(20.dp))
                Text("TRY AN ASK", style = MaterialTheme.typography.labelSmall, color = JarvisBlue)
                Spacer(Modifier.height(10.dp))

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

                Spacer(Modifier.height(18.dp))
                when {
                    muted ->
                        InfoBanner("Microphone mute hai. Koi bhi recording nahi ho rahi. Unmute karne par hi JARVIS sunega.")

                    !online ->
                        InfoBanner("AI brain abhi set nahi hai. Settings me proxy URL aur app token daalein. Offline me simple commands chalengi.")

                    prefs.wakeWord ->
                        InfoBanner("Wake word ON hai. \"Hey Jarvis\" bolne par main \"Ji Sir, boliye\" bolkar sununga. Notification dikhti rahegi.")

                    else ->
                        InfoBanner("Continuous voice chat chahiye? Settings me \"Continuous conversation\" on karein. Wake word Privacy me hai.")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- System dashboard ----------

@Composable
private fun rememberBatteryLevel(): Int {
    val context = LocalContext.current
    fun read(intent: Intent?): Int {
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return if (level >= 0 && scale > 0) (level * 100 / scale) else -1
    }
    var battery by remember { mutableIntStateOf(-1) }
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                battery = read(intent)
            }
        }
        try {
            val sticky = androidx.core.content.ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            battery = read(sticky)
        } catch (_: Exception) {
            // Battery info is only a dashboard extra; ignore failures.
        }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
                // Ignore.
            }
        }
    }
    return battery
}

@Composable
private fun HudDashboard(battery: Int, online: Boolean, voiceEngine: String, wakeOn: Boolean) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(JarvisPanel.copy(alpha = 0.85f))
            .border(1.dp, JarvisLine, shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DashItem(label = "BATTERY", value = if (battery >= 0) "$battery%" else "--", color = if (battery in 0..20) JarvisRed else JarvisGreen)
        DashItem(label = "LINK", value = if (online) "ONLINE" else "OFFLINE", color = if (online) JarvisGreen else JarvisRed)
        DashItem(label = "VOICE", value = voiceEngine, color = if (voiceEngine == "MUTED") JarvisRed else JarvisCyan)
        DashItem(label = "WAKE", value = if (wakeOn) "ON" else "OFF", color = if (wakeOn) JarvisCyan else JarvisTextDim)
    }
}

@Composable
private fun DashItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 8.sp, letterSpacing = 1.2.sp, color = JarvisTextDim, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(Modifier.width(4.dp))
            Text(value, fontSize = 10.sp, letterSpacing = 0.6.sp, color = JarvisIce, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------- Task steps ----------

@Composable
private fun StepsPanel(steps: List<ProgressStep>) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(JarvisPanel.copy(alpha = 0.85f))
            .border(1.dp, JarvisLine, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text("TASK EXECUTION", style = MaterialTheme.typography.labelSmall, color = JarvisBlue)
        Spacer(Modifier.height(6.dp))
        steps.takeLast(5).forEach { step ->
            val color = when {
                !step.done -> JarvisCyan
                step.failed -> JarvisRed
                else -> JarvisGreen
            }
            val mark = when {
                !step.done -> "●"
                step.failed -> "✕"
                else -> "✓"
            }
            Row(
                modifier = Modifier.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(mark, color = color, fontSize = 11.sp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = step.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (step.done && !step.failed) JarvisTextDim else JarvisIce,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ---------- Holographic core ----------

/** Rotating HUD rings around the glowing blue core. */
@Composable
private fun HolographicCore(
    modifier: Modifier = Modifier,
    energy: Float,
    status: AssistantStatus,
    scan: Float,
    muted: Boolean,
) {
    val transition = rememberInfiniteTransition(label = "core")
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
            animation = tween(durationMillis = 14000, easing = LinearEasing),
        ),
        label = "spin",
    )
    val reverseSpin by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
        ),
        label = "reverseSpin",
    )

    val accent = when {
        muted && status == AssistantStatus.Idle -> JarvisRed
        status == AssistantStatus.Listening -> JarvisCyan
        status == AssistantStatus.Thinking -> JarvisAmber
        else -> JarvisBlue
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val u = size.minDimension / 268f
        val e = energy.coerceIn(0f, 1f)
        val idle = status == AssistantStatus.Idle && !muted

        // Outer soft glow.
        val glowRadius = (118f + 4f * pulse + 14f * e) * u
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = (0.30f + 0.10f * pulse + 0.22f * e).coerceAtMost(0.85f)),
                    accent.copy(alpha = 0.08f + 0.06f * e),
                    Color.Transparent,
                ),
                center = center,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = center,
        )

        // Outer bezel ring with tick marks.
        drawCircle(
            color = accent.copy(alpha = 0.20f),
            radius = 124f * u,
            center = center,
            style = Stroke(width = 1f * u),
        )
        val ticks = 72
        for (i in 0 until ticks) {
            val angle = (i * 360f / ticks + spin) * (PI / 180f)
            val long = i % 6 == 0
            val inner = if (long) 112f else 117f
            val outer = 123f
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            drawLine(
                color = accent.copy(alpha = if (long) 0.75f else 0.30f),
                start = Offset(center.x + inner * u * cosA, center.y + inner * u * sinA),
                end = Offset(center.x + outer * u * cosA, center.y + outer * u * sinA),
                strokeWidth = (if (long) 2f else 1f) * u,
                cap = StrokeCap.Round,
            )
        }

        // Rotating outer arcs (clockwise).
        rotate(degrees = spin, pivot = center) {
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(Color.Transparent, accent, JarvisIce, Color.Transparent),
                    center = center,
                ),
                startAngle = 0f,
                sweepAngle = 96f,
                useCenter = false,
                topLeft = Offset(center.x - 104f * u, center.y - 104f * u),
                size = Size(208f * u, 208f * u),
                style = Stroke(width = 3f * u, cap = StrokeCap.Round),
            )
            drawArc(
                color = accent.copy(alpha = 0.6f),
                startAngle = 180f,
                sweepAngle = 46f,
                useCenter = false,
                topLeft = Offset(center.x - 104f * u, center.y - 104f * u),
                size = Size(208f * u, 208f * u),
                style = Stroke(width = 2f * u, cap = StrokeCap.Round),
            )
            // Node dot on the ring.
            drawCircle(
                color = JarvisIce,
                radius = 3.2f * u,
                center = Offset(center.x + 104f * u, center.y),
            )
        }

        // Segmented middle ring (counter-clockwise).
        rotate(degrees = reverseSpin, pivot = center) {
            val segments = 6
            for (s in 0 until segments) {
                drawArc(
                    color = accent.copy(alpha = 0.55f),
                    startAngle = s * 60f + 8f,
                    sweepAngle = 34f,
                    useCenter = false,
                    topLeft = Offset(center.x - 84f * u, center.y - 84f * u),
                    size = Size(168f * u, 168f * u),
                    style = Stroke(width = 1.6f * u, cap = StrokeCap.Round),
                )
            }
        }

        // Listening / thinking radar sweep.
        if (status == AssistantStatus.Listening || status == AssistantStatus.Thinking) {
            rotate(degrees = scan, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color.Transparent, accent.copy(alpha = 0.55f), Color.Transparent),
                        center = center,
                    ),
                    startAngle = -20f,
                    sweepAngle = 40f,
                    useCenter = true,
                    topLeft = Offset(center.x - 70f * u, center.y - 70f * u),
                    size = Size(140f * u, 140f * u),
                )
            }
        }

        // Inner energy ring: grows with the voice level.
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(accent, JarvisCyan, accent),
                center = center,
            ),
            radius = (58f + 3f * e + 2f * pulse * (if (idle) 1f else 0f)) * u,
            center = center,
            style = Stroke(width = (3f + 2f * e) * u),
        )

        drawCircle(
            color = accent.copy(alpha = 0.7f),
            radius = (38f + 4f * e) * u,
            center = center,
            style = Stroke(width = 1.5f * u),
        )

        // The glowing AI core.
        val coreRadius = (17f + 1.5f * pulse + 7f * e + (if (idle) 1.5f * pulse else 0f)) * u
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(JarvisIce, accent, JarvisBlue),
                center = center,
                radius = coreRadius,
            ),
            radius = coreRadius,
            center = center,
        )
        // Tiny bright center dot.
        drawCircle(
            color = JarvisIce.copy(alpha = 0.9f),
            radius = (3f + 2f * e) * u,
            center = center,
        )
    }
}

// ---------- Waveform ----------

/** Blue bars: gentle idle wave, real microphone levels while listening, lively while speaking. */
@Composable
private fun Waveform(modifier: Modifier = Modifier, level: Float, spoken: Boolean, listening: Boolean, muted: Boolean) {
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
        val bars = 37
        val step = size.width / bars
        val barWidth = step * 0.42f
        val mid = size.height / 2f
        val maxHeight = size.height * 0.92f
        val minHeight = 3.dp.toPx()
        val e = level.coerceIn(0f, 1f)
        val amp = when {
            muted && !spoken -> 0.10f
            else -> 0.26f + 0.74f * e
        }

        for (i in 0 until bars) {
            val speed = if (spoken) 1.6f else 1f
            val wave = (sin(phase * speed + i * 0.55f) + 1f) / 2f
            val edge = (sin(i / (bars - 1f) * PI.toFloat()) * 0.78f + 0.22f)
            val shape = 0.30f + 0.70f * wave
            val h = (maxHeight * (0.05f + amp * shape * edge)).coerceAtLeast(minHeight)
            val x = step * i + step / 2f
            val colors = when {
                muted && !spoken -> listOf(JarvisTextDim, JarvisTextDim.copy(alpha = 0.5f))
                speakingColor(spoken, listening) -> listOf(JarvisIce, JarvisCyan, JarvisBlue)
                else -> listOf(JarvisCyan, JarvisBlue)
            }
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = colors,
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

private fun speakingColor(spoken: Boolean, listening: Boolean): Boolean = spoken || listening

// ---------- Buttons ----------

/** Round blue mic button with a soft glow. Tapping it while JARVIS speaks interrupts and listens. */
@Composable
private fun MicButton(listening: Boolean, muted: Boolean, speaking: Boolean, onClick: () -> Unit) {
    val active = listening || speaking
    Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (listening) JarvisCyan else JarvisBlue).copy(alpha = if (muted) 0.12f else 0.45f),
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
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    when {
                        muted -> Brush.verticalGradient(listOf(JarvisPanelHigh, JarvisPanel))
                        active -> Brush.verticalGradient(listOf(JarvisIce, JarvisCyan))
                        else -> Brush.verticalGradient(listOf(JarvisCyan, JarvisBlue))
                    },
                )
                .border(1.dp, if (muted) JarvisLine else JarvisCyan.copy(alpha = 0.7f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(if (listening) R.drawable.ic_check else R.drawable.ic_mic),
                contentDescription = if (listening) "Stop voice input" else "Start voice input",
                tint = if (muted) JarvisTextDim else JarvisBlack,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

/** Emergency microphone shutdown button. Red when the mic is muted. */
@Composable
private fun MuteButton(muted: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(if (muted) JarvisRed else JarvisPanelHigh)
                .border(1.dp, if (muted) JarvisRed else JarvisLine, CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(if (muted) R.drawable.ic_mic_off else R.drawable.ic_mic),
                contentDescription = if (muted) "Unmute microphone" else "Mute microphone",
                tint = if (muted) JarvisBlack else JarvisRed,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = if (muted) "UNMUTE" else "MUTE",
            fontSize = 8.sp,
            letterSpacing = 0.8.sp,
            color = if (muted) JarvisRed else JarvisTextDim,
            fontWeight = FontWeight.Medium,
        )
    }
}
