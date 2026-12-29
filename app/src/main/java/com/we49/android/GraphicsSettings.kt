package com.we49.android

import android.content.Context

enum class Renderer(val label: String) { AUTO("Automatic"), OPENGL("OpenGL ES"), VULKAN("Vulkan (experimental)") }
enum class Aspect(val label: String, val coreValue: Int) { FIT("4:3 fit", 1), FILL("Stretch", 0), ORIGINAL("Original size", 2) }
enum class Preset(val label: String, val resolution: Int, val bilinear: Boolean) {
    LITE("Lite (1x)", 1, false), STANDARD("Standard (2x)", 2, false), HIGH("High (3x)", 3, true)
}

/** All persisted settings. Defaults keep the original rendering (1x, no filtering override). */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var renderer: Renderer
        get() = Renderer.entries[prefs.getInt("renderer", 0)]
        set(v) = put("renderer", v.ordinal)
    var resolution: Int
        get() = prefs.getInt("resolution", 1)
        set(v) = put("resolution", v)
    var bilinear: Boolean
        get() = prefs.getBoolean("bilinear", false)
        set(v) = prefs.edit().putBoolean("bilinear", v).apply()
    var aspect: Aspect
        get() = Aspect.entries[prefs.getInt("aspect", 0)]
        set(v) = put("aspect", v.ordinal)
    var widescreen: Boolean
        get() = prefs.getBoolean("widescreen", false)
        set(v) = prefs.edit().putBoolean("widescreen", v).apply()
    var limitFrameRate: Boolean
        get() = prefs.getBoolean("limit", true)
        set(v) = prefs.edit().putBoolean("limit", v).apply()
    var audio: Boolean
        get() = prefs.getBoolean("audio", true)
        set(v) = prefs.edit().putBoolean("audio", v).apply()
    var showFps: Boolean
        get() = prefs.getBoolean("fps", true)
        set(v) = prefs.edit().putBoolean("fps", v).apply()

    var buttonScale: Float
        get() = prefs.getFloat("scale", 1f)
        set(v) = put("scale", v)
    var opacity: Float
        get() = prefs.getFloat("opacity", 0.55f)
        set(v) = put("opacity", v)
    var deadzone: Float
        get() = prefs.getFloat("deadzone", 0.12f)
        set(v) = put("deadzone", v)
    var curve: Float
        get() = prefs.getFloat("curve", 1f)
        set(v) = put("curve", v)
    var leftHanded: Boolean
        get() = prefs.getBoolean("leftHanded", false)
        set(v) = prefs.edit().putBoolean("leftHanded", v).apply()

    fun offsets(): Map<String, Pair<Float, Float>> =
        prefs.all.keys.filter { it.startsWith("x:") }.associate {
            val id = it.removePrefix("x:")
            id to (prefs.getFloat(it, 0f) to prefs.getFloat("y:$id", 0f))
        }

    fun moveControl(id: String, dx: Float, dy: Float) {
        prefs.edit().putFloat("x:$id", prefs.getFloat("x:$id", 0f) + dx)
            .putFloat("y:$id", prefs.getFloat("y:$id", 0f) + dy).apply()
    }

    fun apply(preset: Preset) { resolution = preset.resolution; bilinear = preset.bilinear }
    fun reset() = prefs.edit().clear().apply()

    private fun put(key: String, value: Int) = prefs.edit().putInt(key, value).apply()
    private fun put(key: String, value: Float) = prefs.edit().putFloat(key, value).apply()
}
