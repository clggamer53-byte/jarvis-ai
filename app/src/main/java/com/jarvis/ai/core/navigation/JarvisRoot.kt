package com.jarvis.ai.core.navigation

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.R
import com.jarvis.ai.core.JarvisGraph
import com.jarvis.ai.core.Permissions
import com.jarvis.ai.core.ui.components.ConfirmCard
import com.jarvis.ai.core.ui.theme.JarvisBlack
import com.jarvis.ai.core.ui.theme.JarvisBlue
import com.jarvis.ai.core.ui.theme.JarvisInk
import com.jarvis.ai.core.ui.theme.JarvisLine
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.features.chat.ChatScreen
import com.jarvis.ai.features.core.AiCoreScreen
import com.jarvis.ai.features.history.HistoryScreen
import com.jarvis.ai.features.integrations.IntegrationsScreen
import com.jarvis.ai.features.lock.LockScreen
import com.jarvis.ai.features.privacy.PrivacyScreen
import com.jarvis.ai.features.settings.SettingsScreen
import com.jarvis.ai.features.splash.SplashScreen
import com.jarvis.ai.voice.wake.WakeWordService
import kotlinx.coroutines.delay

/** Bottom bar tabs. Short labels keep the bar clean; screens use full titles. */
enum class JarvisTab(val label: String, @DrawableRes val icon: Int) {
    Core("Core", R.drawable.ic_core),
    Chat("Chat", R.drawable.ic_chat),
    History("Tasks", R.drawable.ic_history),
    Integrations("Tools", R.drawable.ic_integrations),
    Settings("Settings", R.drawable.ic_settings),
}

/**
 * Root of the app: splash intro, then the app lock (when switched on), then
 * the main screens.
 */
@Composable
fun JarvisRoot() {
    if (!JarvisGraph.isReady) return

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var unlocked by rememberSaveable { mutableStateOf(!JarvisGraph.prefs.requireLock) }

    val stage = when {
        showSplash -> 0
        !unlocked -> 1
        else -> 2
    }

    Crossfade(
        targetState = stage,
        animationSpec = tween(durationMillis = 450),
        label = "rootStage",
    ) { current ->
        when (current) {
            0 -> SplashScreen(onFinished = { showSplash = false })
            1 -> LockScreen(onUnlocked = { unlocked = true })
            else -> JarvisHome()
        }
    }
}

@Composable
private fun JarvisHome() {
    val controller = JarvisGraph.controller
    val prefs = JarvisGraph.prefs

    var tabName by rememberSaveable { mutableStateOf(JarvisTab.Core.name) }
    val tab = JarvisTab.valueOf(tabName)
    var showPrivacy by rememberSaveable { mutableStateOf(false) }

    // After the microphone permission is allowed, start the wake word service
    // as soon as the app is in the foreground (Android allows it only then).
    val context = LocalContext.current
    LaunchedEffect(prefs.wakeWord) {
        while (prefs.wakeWord) {
            if (Permissions.has(context, Manifest.permission.RECORD_AUDIO) && !WakeWordService.isRunning) {
                controller.startWakeServiceIfAllowed()
            }
            delay(1500)
        }
    }

    BackHandler(enabled = showPrivacy) { showPrivacy = false }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = JarvisBlack,
        bottomBar = {
            if (!showPrivacy) {
                JarvisBottomBar(
                    current = tab,
                    onSelect = { tabName = it.name },
                )
            }
        },
    ) { innerPadding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        Box(modifier = Modifier.fillMaxSize()) {
            if (showPrivacy) {
                PrivacyScreen(
                    modifier = modifier,
                    controller = controller,
                    prefs = prefs,
                    onBack = { showPrivacy = false },
                )
            } else {
                when (tab) {
                    JarvisTab.Core -> AiCoreScreen(
                        modifier = modifier,
                        controller = controller,
                        prefs = prefs,
                        onOpenPrivacy = { showPrivacy = true },
                    )

                    JarvisTab.Chat -> ChatScreen(
                        modifier = modifier,
                        controller = controller,
                    )

                    JarvisTab.History -> HistoryScreen(
                        modifier = modifier,
                        controller = controller,
                    )

                    JarvisTab.Integrations -> IntegrationsScreen(
                        modifier = modifier,
                        controller = controller,
                        prefs = prefs,
                    )

                    JarvisTab.Settings -> SettingsScreen(
                        modifier = modifier,
                        controller = controller,
                        prefs = prefs,
                        onOpenPrivacy = { showPrivacy = true },
                        onOpenIntegrations = { tabName = JarvisTab.Integrations.name },
                    )
                }
            }

            // If a risky action waits for confirmation while another tab is open, show the card here too.
            val pending = controller.pendingConfirmation
            if (!showPrivacy && pending != null && tab != JarvisTab.Core && tab != JarvisTab.Chat) {
                ConfirmCard(
                    request = pending,
                    onConfirm = { controller.confirmPending() },
                    onCancel = { controller.cancelPending() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun JarvisBottomBar(current: JarvisTab, onSelect: (JarvisTab) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(JarvisInk)
            .navigationBarsPadding(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(JarvisLine),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            JarvisTab.entries.forEach { item ->
                val selected = item == current
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(item) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) JarvisBlue.copy(alpha = 0.16f) else JarvisInk),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(item.icon),
                            contentDescription = item.label,
                            tint = if (selected) JarvisBlue else JarvisTextDim,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) JarvisBlue else JarvisTextDim,
                    )
                }
            }
        }
    }
}
