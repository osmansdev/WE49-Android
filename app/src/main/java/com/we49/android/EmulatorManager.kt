package com.we49.android

import android.content.Context
import android.view.Surface

/** Owns the single native session. Main thread only. */
object EmulatorManager {
    private var initialized = false
    private var loaded: String? = null
    var userPaused = false
        private set

    fun initialize(context: Context) {
        if (initialized) return
        val app = context.applicationContext
        NativeBridge.initialize(app.filesDir.absolutePath, app.cacheDir.absolutePath, app.assets, app.contentResolver)
        initialized = true
    }

    /** The core expects "content:/authority/..." (single slash); it restores the URI itself. */
    fun corePath(uri: String) = uri.replaceFirst("content://", "content:/")

    fun onSurface(surface: Surface, uri: String, settings: Settings) {
        NativeBridge.configureGraphics(settings.resolution, settings.bilinear, settings.aspect.coreValue, settings.widescreen, settings.limitFrameRate)
        NativeBridge.attachSurface(surface, settings.renderer == Renderer.VULKAN)
        if (loaded != uri) {
            NativeBridge.loadGame(corePath(uri), settings.audio)
            loaded = uri
            userPaused = false
        } else if (!userPaused) {
            NativeBridge.resume()
        }
    }

    fun setUserPaused(paused: Boolean) {
        userPaused = paused
        if (paused) NativeBridge.pause() else NativeBridge.resume()
    }

    fun onBackground() { if (loaded != null) NativeBridge.pause() }
    fun onForeground() { if (loaded != null && !userPaused) NativeBridge.resume() }

    fun shutdown() {
        if (!initialized) return
        NativeBridge.shutdownSession()
        loaded = null
        userPaused = false
    }
}
