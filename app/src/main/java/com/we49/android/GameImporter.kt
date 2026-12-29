package com.we49.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONObject

object GameImporter {
    /** Validates a picked document. Runs file I/O: call off the main thread. Throws with a readable message. */
    fun import(context: Context, uri: Uri): Game {
        val resolver = context.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: uri.lastPathSegment ?: "disc.iso"
        require(name.endsWith(".iso", ignoreCase = true)) { "Choose an .iso file (got “$name”)." }
        val info = (resolver.openFileDescriptor(uri, "r") ?: error("Cannot open the file.")).use {
            require(it.statSize >= 0) { "This location does not allow random access. Copy the ISO to local storage." }
            JSONObject(NativeBridge.inspectIso(it.fd))
        }
        require(info.getBoolean("valid")) { info.getString("error") }
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Game(uri.toString(), name, info.getLong("size"), info.getString("serial"), info.getString("boot"), info.getString("video"))
    }
}
