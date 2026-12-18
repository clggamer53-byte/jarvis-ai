package com.jarvis.ai.core.navigation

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.jarvis.ai.core.ui.theme.JarvisBlack
import com.jarvis.ai.core.ui.theme.JarvisBlue
import com.jarvis.ai.core.ui.theme.JarvisInk
import com.jarvis.ai.core.ui.theme.JarvisLine
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.data.prefs.AppPrefs
import com.jarvis.ai.features.chat.ChatScreen
import com.jarvis.ai.features.core.AiCoreScreen
import com.jarvis.ai.features.history.HistoryScreen
import com.jarvis.ai.features.integrations.IntegrationsScreen
import com.jarvis.ai.features.privacy.PrivacyScreen
import com.jarvis.ai.features.settings.SettingsScreen
import com.jarvis.ai.features.splash.SplashScreen

/** Bottom bar tabs. Short labels keep the bar clean; screens use full titles. */
enum class JarvisTab(val label: String, @DrawableRes val icon: Int) {
    Core("Core", R.drawable.ic_core),
    Chat("Chat", R.drawable.ic_chat),
    History("Tasks", R.drawable.ic_history),
    Integrations("Tools", R.drawable.ic_integrations),
    Settings("Settings", R.drawable.ic_settings),
}

/**
 * Root of the app: splash intro first, then the main screens.
 * All navigation is simple state (no extra library needed), and the system
 * Back button closes the Privacy screen before it leaves the app.
 */
@Composable
fun JarvisRoot() {
    var showSplash by rememberSaveable { mutableStateOf(true) }

    Crossfade(
        targetState = showSplash,
        animationSpec = tween(durationMillis = 500),
        label = "splashToHome",
    ) { splashVisible ->
        if (splashVisible) {
            SplashScreen(onFinished = { showSplash = false })
        } else {
            JarvisHome()
        }
    }
}

@Composable
private fun JarvisHome() {
    val context = LocalContext.current
    val prefs = remember { AppPrefs(context) }

    var tabName by rememberSaveable { mutableStateOf(JarvisTab.Core.name) }
    val tab = JarvisTab.valueOf(tabName)
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    // A question tapped on the Core screen, sent when the Chat tab opens.
    var pendingQuestion by remember { mutableStateOf<String?>(null) }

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

        if (showPrivacy) {
            PrivacyScreen(
                modifier = modifier,
                prefs = prefs,
                onBack = { showPrivacy = false },
            )
        } else {
            when (tab) {
                JarvisTab.Core -> AiCoreScreen(
                    modifier = modifier,
                    onOpenChat = { question ->
                        pendingQuestion = question
                        tabName = JarvisTab.Chat.name
                    },
                    onOpenPrivacy = { showPrivacy = true },
                )

                JarvisTab.Chat -> ChatScreen(
                    modifier = modifier,
                    pendingQuestion = pendingQuestion,
                    onPendingConsumed = { pendingQuestion = null },
                )

                JarvisTab.History -> HistoryScreen(modifier = modifier)

                JarvisTab.Integrations -> IntegrationsScreen(modifier = modifier)

                JarvisTab.Settings -> SettingsScreen(
                    modifier = modifier,
                    prefs = prefs,
                    onOpenPrivacy = { showPrivacy = true },
                    onOpenIntegrations = { tabName = JarvisTab.Integrations.name },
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
