package com.jarvis.ai

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jarvis.ai.core.navigation.JarvisRoot
import com.jarvis.ai.core.ui.theme.JarvisTheme

/**
 * The only Activity in the app. All screens are drawn with Jetpack Compose.
 * Phase 3 shows a short splash, then the Core, Chat, Task History,
 * Integrations, Privacy and Settings screens.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind the status and navigation bars, with light icons on black.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            JarvisTheme {
                JarvisRoot()
            }
        }
    }
}
