package com.jarvis.ai

import android.Manifest
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.jarvis.ai.core.ActivityHolder
import com.jarvis.ai.core.JarvisGraph
import com.jarvis.ai.core.Permissions
import com.jarvis.ai.core.navigation.JarvisRoot
import com.jarvis.ai.core.ui.theme.JarvisTheme
import com.jarvis.ai.voice.wake.WakeWordService

/**
 * The only Activity in the app. All screens are drawn with Jetpack Compose.
 * It extends FragmentActivity so the biometric app lock can be shown.
 */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        ActivityHolder.attach(this)
        applyLockFlags()
        setContent {
            JarvisTheme {
                JarvisRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyLockFlags()
        // If the wake word was switched on before and the service is not running, start it again.
        if (JarvisGraph.isReady && JarvisGraph.prefs.wakeWord &&
            Permissions.has(this, Manifest.permission.RECORD_AUDIO) &&
            !WakeWordService.isRunning
        ) {
            JarvisGraph.controller.startWakeServiceIfAllowed()
        }
    }

    override fun onDestroy() {
        ActivityHolder.detach(this)
        super.onDestroy()
    }

    /** Hide the app from screenshots and the recent-apps preview while the lock is on. */
    private fun applyLockFlags() {
        if (!JarvisGraph.isReady) return
        if (JarvisGraph.prefs.requireLock) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
