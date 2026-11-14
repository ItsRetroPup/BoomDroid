package io.github.itsretropup.boomdroid.library

import android.content.Context
import java.io.File

/**
 * Where BoomDroid keeps files. Everything lives in the app's own folder on shared storage,
 * Android/data/io.github.itsretropup.boomdroid/files/:
 *
 *   iwads/     game files (Freedoom, plus the ones you import)
 *   mods/      PWADs, PK3s and DeHackEd patches you import (used from milestone 5)
 *   saves/     saved games, one folder per engine and game
 *   configs/   engine settings files
 *
 * Why this folder? Android gives every app this folder without asking for any permission,
 * and deletes it when the app is uninstalled. Over USB on a computer you can still see it,
 * which makes backing up saves easy.
 */
class Storage(context: Context) {
    // getExternalFilesDir can return null if shared storage isn't available (very rare);
    // then fall back to the app's private internal folder.
    val root: File = context.getExternalFilesDir(null) ?: context.filesDir

    val iwads = dir("iwads")
    val mods = dir("mods")
    val saves = dir("saves")
    val configs = dir("configs")

    private fun dir(name: String) = File(root, name).apply { mkdirs() }

    init {
        // Milestone 3 kept Freedoom and Chocolate Doom's settings in the private internal
        // folder. Move the settings over once, and delete the old Freedoom copies (they're
        // copied again from the APK when needed) so they don't waste 57 MB.
        val oldConfig = File(context.filesDir, "chocolate-doom")
        val newConfig = File(configs, "chocolate-doom")
        if (oldConfig.exists() && !newConfig.exists()) oldConfig.copyRecursively(newConfig)
        oldConfig.deleteRecursively()
        File(context.filesDir, "iwads").deleteRecursively()
        // Chocolate Doom's saves from milestone 3 were in <internal>/savegames/<wad name>/.
        val oldSaves = File(context.filesDir, "savegames")
        if (oldSaves.exists()) {
            oldSaves.copyRecursively(File(saves, "chocolate-doom"), overwrite = false)
            oldSaves.deleteRecursively()
        }
    }
}
