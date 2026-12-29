package com.we49.android

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.File

class We49App : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { File(filesDir, "last_crash.txt").writeText(error.stackTraceToString()) }
            previous?.uncaughtException(thread, error)
        }
    }
}

/** Last native crash / ANR as recorded by Android (API 30+), plus the last Java stack trace. */
fun diagnostics(context: Context): String {
    val lines = mutableListOf<String>()
    if (Build.VERSION.SDK_INT >= 30) {
        val manager = context.getSystemService(ActivityManager::class.java)
        manager.getHistoricalProcessExitReasons(context.packageName, 0, 5)
            .filter { it.reason == ApplicationExitInfo.REASON_CRASH_NATIVE || it.reason == ApplicationExitInfo.REASON_ANR || it.reason == ApplicationExitInfo.REASON_CRASH }
            .forEach { lines += "exit reason ${it.reason}: ${it.description.orEmpty()}" }
    }
    File(context.filesDir, "last_crash.txt").takeIf { it.exists() }?.let { lines += it.readText().take(1500) }
    return lines.joinToString("\n").ifEmpty { "No crashes recorded." }
}
