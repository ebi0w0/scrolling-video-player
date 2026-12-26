package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi

class FrameApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    @OptIn(UnstableApi::class)
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            container.thumbnailLoader.trimMemory()
        }
    }
}
