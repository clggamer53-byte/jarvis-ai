package com.jarvis.ai.features.lock

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.jarvis.ai.R
import com.jarvis.ai.core.ui.components.JarvisBackground
import com.jarvis.ai.core.ui.components.PillButton
import com.jarvis.ai.core.ui.theme.JarvisCyan
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisTextDim

/** Lock screen shown before JARVIS opens when the app lock is on. */
@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }

    fun askFingerprint() {
        val activity = context as? FragmentActivity
        if (activity == null) {
            message = "Lock screen is not available here."
            return
        }
        val manager = BiometricManager.from(context)
        val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (manager.canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) {
            message = "Is phone par fingerprint ya screen lock set nahi hai. Phone settings me fingerprint/PIN lagayein, ya Privacy me app lock band karein."
            return
        }
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlocked()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    message = "Unlock cancelled. Tap the button to try again."
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("JARVIS AI locked")
            .setSubtitle("Fingerprint, face ya PIN se kholein")
            .setAllowedAuthenticators(allowed)
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(Unit) { askFingerprint() }

    JarvisBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lock),
                contentDescription = null,
                tint = JarvisCyan,
                modifier = Modifier.size(64.dp),
            )
            Spacer(Modifier.height(18.dp))
            Text("JARVIS AI is locked", style = MaterialTheme.typography.titleLarge, color = JarvisIce)
            Spacer(Modifier.height(8.dp))
            Text(
                text = message ?: "Apni identity verify karein.",
                style = MaterialTheme.typography.bodySmall,
                color = JarvisTextDim,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            PillButton(
                text = "Unlock with fingerprint or PIN",
                onClick = { askFingerprint() },
                filled = true,
            )
        }
    }
}
