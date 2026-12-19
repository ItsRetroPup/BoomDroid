package io.github.itsretropup.boomdroid.library

import android.content.Context
import android.content.SharedPreferences
import java.io.File

/**
 * Where saves and launch shortcuts go. By default both live inside the BoomDroid folder
 * (saves/ and shortcuts/), but you can point either one somewhere else in Settings:
 *  - saves in a folder that a sync app (Syncthing, say) keeps in step with your other devices,
 *  - shortcuts in the folder your frontend (ES-DE, Daijishō...) reads its game list from.
 *
 * Only a custom choice is remembered. "No choice" means "the default inside the BoomDroid
 * folder", so the default follows the BoomDroid folder if you ever move it.
 *
 * Like [DataFolder], the choices are kept in SharedPreferences. They're read once at start
 * ([init], from MainActivity) and kept in memory, so code without a Context (saving profiles,
 * building a game's command line) can still ask where things go. Before [init], or in unit
 * tests, everything is simply the default.
 */
object CustomFolders {

    /** The two folders you can move. [key] is its name in the settings file, [defaultName] its folder inside the BoomDroid folder. */
    enum class Kind(val key: String, val defaultName: String, val label: String) {
        SAVES("saves_folder", "saves", "saves folder"),
        SHORTCUTS("shortcuts_folder", "shortcuts", "shortcuts folder"),
    }

    private const val PREFS = "boomdroid"
    private var prefs: SharedPreferences? = null
    private val chosen = mutableMapOf<Kind, File?>()

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        for (kind in Kind.entries) chosen[kind] = p.getString(kind.key, null)?.let(::File)
    }

    /** Your own folder for [kind], or null when it's the default. */
    fun custom(kind: Kind): File? = chosen[kind]

    /** The folder [kind] really uses: your own one, or the default inside [root] (the BoomDroid folder). */
    fun resolve(kind: Kind, root: File): File = custom(kind) ?: defaultFor(kind, root)

    fun defaultFor(kind: Kind, root: File) = File(root, kind.defaultName)

    fun saves(root: File) = resolve(Kind.SAVES, root)
    fun shortcuts(root: File) = resolve(Kind.SHORTCUTS, root)

    /** Remembers [folder] for [kind]; null goes back to the default. */
    fun set(kind: Kind, folder: File?) {
        chosen[kind] = folder
        prefs?.edit()?.apply { if (folder == null) remove(kind.key) else putString(kind.key, folder.absolutePath) }?.apply()
    }

    /**
     * Why [picked] can't be used as the [kind] folder, in words for the screen, or null if it's fine.
     * [current] is the folder in use now and [root] the BoomDroid folder.
     *
     * Saves get the stricter checks, because their files can be moved from one folder to the other:
     *  - not inside the current one, or holding it, or the move would chase its own tail,
     *  - not the BoomDroid folder itself or one of its game, mod, settings or art folders. Saves
     *    are kept in one folder per engine (uzdoom/, raze/...), and configs/ already has folders
     *    with those names, so the two would get mixed up.
     * Shortcuts are just small files BoomDroid can write again at any time, so any folder will do.
     */
    fun problem(kind: Kind, current: File, picked: File, root: File): String? {
        // canonicalFile is a path's one true spelling ("a/./b/../c" becomes "a/c"), so different
        // spellings of the same folder compare as equal.
        val old = current.canonicalFile.path
        val new = picked.canonicalFile.path
        if (old == new) return "That's already your ${kind.label}."
        if (kind != Kind.SAVES) return null
        val home = root.canonicalFile.path
        val ownFolders = DataFolder.SUBFOLDERS.filter { it != Kind.SAVES.defaultName }.map { File(root, it).canonicalFile.path }
        return when {
            new == home || ownFolders.any { new == it || new.startsWith("$it/") } ->
                "Pick a folder outside BoomDroid's own game, mod, settings and art folders."
            new.startsWith("$old/") -> "The new folder can't be inside your current saves folder."
            old.startsWith("$new/") -> "The new folder can't contain your current saves folder."
            else -> null
        }
    }
}
