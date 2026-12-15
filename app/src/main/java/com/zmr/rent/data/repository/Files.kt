package com.zmr.rent.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns

/** The name a picked file has in WhatsApp, Files or an email app, or else the last part of its address. */
internal fun Context.displayName(uri: Uri): String = try {
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
} catch (e: Exception) {
    // A file another app no longer lets us read: fall back to its address.
    null
} ?: uri.lastPathSegment.orEmpty()

/** Letters, digits and dashes only, so the text is safe in a file or folder name on any phone. */
internal fun String.toFileNamePart(): String = replace(Regex("[^A-Za-z0-9-]+"), "-").trim('-')
