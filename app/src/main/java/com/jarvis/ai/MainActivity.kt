package com.jarvis.ai

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jarvis.ai.core.ui.theme.JarvisTheme
import com.jarvis.ai.features.splash.SplashScreen

/**
 * The only Activity in the app. All screens are drawn with Jetpack Compose.
 * Phase 2 shows the black JARVIS AI splash screen.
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
                SplashScreen()
            }
        }
    }
}
