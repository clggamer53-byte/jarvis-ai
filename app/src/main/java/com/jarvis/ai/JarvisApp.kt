package com.jarvis.ai

import android.app.Application
import com.jarvis.ai.core.JarvisGraph

/** JARVIS AI application class. Builds the small dependency graph once. */
class JarvisApp : Application() {
    override fun onCreate() {
        super.onCreate()
        JarvisGraph.init(this)
    }
}
