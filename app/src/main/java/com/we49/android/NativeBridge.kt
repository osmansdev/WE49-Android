package com.we49.android

import android.content.ContentResolver
import android.content.res.AssetManager
import android.view.Surface

/** JNI surface of libwe49.so. Call from the main thread (inspectIso may run on any thread). */
object NativeBridge {
    init { System.loadLibrary("we49") }

    external fun initialize(filesDir: String, cacheDir: String, assets: AssetManager, resolver: ContentResolver)
    external fun inspectIso(fd: Int): String
    external fun configureGraphics(resolution: Int, bilinear: Boolean, aspect: Int, widescreen: Boolean, limitFrameRate: Boolean)
    external fun attachSurface(surface: Surface, vulkan: Boolean)
    external fun loadGame(path: String, audio: Boolean)
    external fun resume()
    external fun pause()
    external fun reset()
    external fun shutdownSession()
    external fun setInput(button: Int, value: Float)
    external fun saveState(slot: Int): Boolean
    external fun loadState(slot: Int): Boolean
    external fun takeStats(): IntArray
}
