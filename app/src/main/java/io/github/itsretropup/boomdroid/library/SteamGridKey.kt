package io.github.itsretropup.boomdroid.library

import android.content.Context
import java.io.File

/**
 * Keeps your SteamGridDB API key on this device.
 *
 * It's a small file in Android's "no backup" folder (noBackupFilesDir). Android backs up most
 * app settings to your Google account, but never that folder, so the key stays on the
 * handheld. It's private to BoomDroid, and it's only ever sent to SteamGridDB itself.
 */
object SteamGridKey {
    private fun file(context: Context) = File(context.noBackupFilesDir, "steamgriddb_key")

    /** The key, or "" if you haven't entered one. */
    fun load(context: Context): String =
        file(context).takeIf { it.exists() }?.readText()?.trim().orEmpty()

    /** Saves [key]; a blank key removes it. */
    fun save(context: Context, key: String) {
        if (key.isBlank()) file(context).delete() else file(context).writeText(key.trim())
    }

    /** "••••1a2b": enough to recognise your key on screen without showing it. */
    fun masked(key: String): String = if (key.length <= 4) "••••" else "••••" + key.takeLast(4)
}
