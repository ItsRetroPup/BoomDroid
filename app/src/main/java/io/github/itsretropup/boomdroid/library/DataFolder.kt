package io.github.itsretropup.boomdroid.library

import android.content.Context
import android.os.StatFs
import java.io.File

/**
 * The BoomDroid folder: one folder holding everything you add or make, so you can copy files
 * in from a computer and back them up in one go. The setup wizard asks where it lives.
 *
 *   iwads/    game files (doom2.wad...). BoomDroid ships none: you add your own.
 *   mods/     WADs, PK3s and .deh patches (milestone 5)
 *   saves/    saved games, one folder per engine and game
 *   configs/  the engines' settings files
 *   art/      your own box art (milestone 6)
 *
 * The choice is remembered in SharedPreferences: a small settings file Android keeps for the
 * app, read and written as name/value pairs.
 */
object DataFolder {

    val SUBFOLDERS = listOf("iwads", "mods", "saves", "configs", "art")

    private const val PREFS = "boomdroid"
    private const val KEY = "data_folder"

    /** The chosen folder, or null before the setup wizard has run. */
    fun get(context: Context): File? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)?.let(::File)

    /** Creates [folder] and its subfolders, without choosing it yet. Returns false if they can't be created. */
    fun prepare(folder: File): Boolean {
        for (name in SUBFOLDERS) File(folder, name).mkdirs()
        return SUBFOLDERS.all { File(folder, it).isDirectory }
    }

    /** Remembers [folder] and creates it and its subfolders. Returns false if it can't be created. */
    fun choose(context: Context, folder: File): Boolean {
        if (!prepare(folder)) return false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, folder.absolutePath).apply()
        return true
    }

    /**
     * One place the folder could live: the built-in storage or an SD card.
     * [root] is the storage's top folder (/storage/emulated/0), [folder] the suggested
     * BoomDroid folder on it.
     */
    data class Place(val name: String, val root: File, val folder: File, val removable: Boolean, val freeBytes: Long)

    /**
     * Where the folder could go. Android doesn't simply list "the SD card's path", but it does
     * give each storage area's app folder, like /storage/1234-ABCD/Android/data/<our app>/files.
     * Cutting that at "/Android/" gives the storage area's top folder, /storage/1234-ABCD.
     * The first one is always the built-in storage.
     */
    fun places(context: Context): List<Place> =
        context.getExternalFilesDirs(null).filterNotNull().mapIndexedNotNull { index, appFolder ->
            val root = appFolder.absolutePath.substringBefore("/Android/", missingDelimiterValue = "")
            if (root.isEmpty()) return@mapIndexedNotNull null
            val free = runCatching { StatFs(root).availableBytes }.getOrDefault(0L)
            Place(
                name = if (index == 0) "Internal storage" else "SD card",
                root = File(root),
                folder = File(root, "BoomDroid"),
                removable = index > 0,
                freeBytes = free,
            )
        }
}

/** "87 GB", "512 MB": a size for people, not bytes. */
fun formatSize(bytes: Long): String {
    val gb = bytes / 1_000_000_000.0
    return if (gb >= 1) "%.0f GB".format(gb) else "%.0f MB".format(bytes / 1_000_000.0)
}
