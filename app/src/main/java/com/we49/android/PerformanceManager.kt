package com.we49.android

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock

enum class Profile(val label: String, val preset: Preset) {
    BATTERY("Battery", Preset.LITE), BALANCED("Balanced", Preset.STANDARD), MAXIMUM("Maximum performance", Preset.HIGH)
}

/** Only values Android actually reports. */
class PerformanceManager(private val context: Context) {
    private var lastCpu = Process.getElapsedCpuTime()
    private var lastWall = SystemClock.elapsedRealtime()

    /** Process CPU time over wall time since the previous call; 100% = one full core. */
    fun cpuPercent(): Int {
        val cpu = Process.getElapsedCpuTime()
        val wall = SystemClock.elapsedRealtime()
        val percent = if (wall > lastWall) ((cpu - lastCpu) * 100 / (wall - lastWall)).toInt() else 0
        lastCpu = cpu
        lastWall = wall
        return percent
    }

    fun memoryMb(): Int = (Debug.getPss() / 1024).toInt()

    fun thermal(): String {
        val status = if (Build.VERSION.SDK_INT >= 29) {
            val names = listOf("none", "light", "moderate", "severe", "critical", "emergency", "shutdown")
            names.getOrElse(context.getSystemService(PowerManager::class.java).currentThermalStatus) { "unknown" }
        } else "unavailable"
        val tenths = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        return if (tenths >= 0) "$status, battery ${tenths / 10.0} °C" else status
    }

    fun device(): String {
        val gles = context.getSystemService(ActivityManager::class.java).deviceConfigurationInfo.glEsVersion
        return "${Build.MANUFACTURER} ${Build.MODEL}, ${Runtime.getRuntime().availableProcessors()} cores, OpenGL ES $gles"
    }
}
