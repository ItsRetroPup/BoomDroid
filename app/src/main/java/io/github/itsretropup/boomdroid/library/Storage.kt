package io.github.itsretropup.boomdroid.library

import android.content.Context
import java.io.File

/**
 * Where BoomDroid keeps files: the data folder chosen in the onboarding wizard
 * ([DataFolder]), for example /storage/emulated/0/BoomDroid, holding:
 *
 *   iwads/     game files (Freedoom, plus the ones you import)
 *   mods/      PWADs, PK3s and DeHackEd patches you import
 *   saves/     saved games, one folder per engine and game or profile
 *   configs/   engine settings files
 *   art/       your own pictures for games and profiles (see ArtLoader)
 *
 * Until the wizard has run (and for anyone who picks it), it's BoomDroid's own folder,
 * Android/data/io.github.itsretropup.boomdroid/files/, which needs no permission but is
 * deleted when the app is uninstalled.
 *
 * [root] can be given directly, which the folder mover uses to talk about the old and new
 * folders at the same time.
 */
class Storage(context: Context, val root: File = DataFolder.chosen(context) ?: DataFolder.appFolder(context)) {

    val iwads = dir("iwads")
    val mods = dir("mods")
    val saves = dir("saves")
    val configs = dir("configs")
    val art = dir("art")

    private fun dir(name: String) = File(root, name).apply { mkdirs() }

    init {
        // Milestone 3 kept Freedoom and Chocolate Doom's settings in the private internal
        // folder. Move the settings over once, and delete the old Freedoom copies (they're
        // copied again from the APK when needed) so they don't waste 57 MB.
        val oldConfig = File(context.filesDir, "chocolate-doom")
        val newConfig = File(configs, "chocolate-doom")
        if (oldConfig.exists() && !newConfig.exists()) oldConfig.copyRecursively(newConfig)
        oldConfig.deleteRecursively()
        // (Unless the data folder *is* the private folder, on a device with no shared storage.)
        if (root != context.filesDir) File(context.filesDir, "iwads").deleteRecursively()
        // Chocolate Doom's saves from milestone 3 were in <internal>/savegames/<wad name>/.
        val oldSaves = File(context.filesDir, "savegames")
        if (oldSaves.exists()) {
            oldSaves.copyRecursively(File(saves, "chocolate-doom"), overwrite = false)
            oldSaves.deleteRecursively()
        }
    }
}
