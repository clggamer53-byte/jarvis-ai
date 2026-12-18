package com.jarvis.ai.core

import android.app.Application
import com.jarvis.ai.data.prefs.AppPrefs
import com.jarvis.ai.data.remote.ClaudeProxyClient
import com.jarvis.ai.data.secure.SecureConfig
import com.jarvis.ai.data.store.JarvisStore
import com.jarvis.ai.voice.tts.TtsManager

/** Simple hand-written dependency graph. One app, one process, no DI library needed. */
object JarvisGraph {
    lateinit var app: Application
        private set
    lateinit var prefs: AppPrefs
        private set
    lateinit var store: JarvisStore
        private set
    lateinit var config: SecureConfig
        private set
    lateinit var client: ClaudeProxyClient
        private set
    lateinit var tts: TtsManager
        private set
    lateinit var controller: AssistantController
        private set

    @Volatile
    var isReady: Boolean = false
        private set

    fun init(application: Application) {
        if (isReady) return
        synchronized(this) {
            if (isReady) return
            app = application
            prefs = AppPrefs(application)
            store = JarvisStore(application)
            store.persistMessages = prefs.saveHistory
            config = SecureConfig(application)
            client = ClaudeProxyClient(config)
            tts = TtsManager(application, prefs, config, client)
            controller = AssistantController(application, prefs, store, config, client, tts)
            isReady = true
        }
    }
}
