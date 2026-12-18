package com.jarvis.ai.features.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jarvis.ai.R
import com.jarvis.ai.core.ui.theme.JarvisBlack
import com.jarvis.ai.core.ui.theme.JarvisBlue
import com.jarvis.ai.core.ui.theme.JarvisCyan
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.core.ui.theme.JarvisTheme
import kotlinx.coroutines.delay

/** How long the splash intro stays on screen before the Core screen opens. */
private const val SPLASH_DURATION_MS = 1600L

/**
 * Short black JARVIS AI splash intro: a pulsing blue core, the app name and
 * a tagline. After [SPLASH_DURATION_MS] it calls [onFinished] and the
 * main screens take over.
 */
@Composable
fun SplashScreen(
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {},
) {
    LaunchedEffect(Unit) {
        delay(SPLASH_DURATION_MS)
        onFinished()
    }

    val transition = rememberInfiniteTransition(label = "splashPulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(JarvisBlack)
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            JarvisMark(
                pulse = pulse,
                modifier = Modifier.size(220.dp),
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayLarge,
                color = JarvisIce,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(20.dp))

            // Thin blue line that fades out at both ends.
            Box(
                modifier = Modifier
                    .width(150.dp)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, JarvisBlue, Color.Transparent),
                        ),
                    ),
            )

            Spacer(Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.labelSmall,
                color = JarvisTextDim,
                textAlign = TextAlign.Center,
            )
        }

        Text(
            text = stringResource(R.string.splash_starting),
            style = MaterialTheme.typography.labelSmall,
            color = JarvisTextDim.copy(alpha = 0.45f + 0.55f * pulse),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 56.dp),
        )
    }
}

/** The glowing blue core, drawn with Compose Canvas. */
@Composable
private fun JarvisMark(pulse: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val unit = size.minDimension / 220f

        // Soft blue glow behind the rings.
        val glowRadius = (104f + 6f * pulse) * unit
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    JarvisBlue.copy(alpha = 0.32f + 0.16f * pulse),
                    JarvisBlue.copy(alpha = 0.08f),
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
            color = JarvisCyan.copy(alpha = 0.20f + 0.20f * pulse),
            radius = 72f * unit,
            center = center,
            style = Stroke(width = 1.5f * unit),
        )

        // Main ring with a blue-to-cyan sweep.
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(JarvisBlue, JarvisCyan, JarvisBlue),
                center = center,
            ),
            radius = 56f * unit,
            center = center,
            style = Stroke(width = 3f * unit),
        )

        // Inner ring.
        drawCircle(
            color = JarvisCyan.copy(alpha = 0.75f),
            radius = 34f * unit,
            center = center,
            style = Stroke(width = 1.5f * unit),
        )

        // Bright core.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(JarvisIce, JarvisCyan),
                center = center,
                radius = 16f * unit,
            ),
            radius = 14f * unit,
            center = center,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 360, heightDp = 780)
@Composable
private fun SplashScreenPreview() {
    JarvisTheme {
        SplashScreen()
    }
}
