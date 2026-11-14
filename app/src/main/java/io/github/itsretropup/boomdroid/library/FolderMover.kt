package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.library.db.GameFileDao
import java.io.File

/**
 * Moves everything from one data folder to another, and updates the library to match.
 * Used by the onboarding wizard (from BoomDroid's app folder to the folder you chose), and
 * again whenever you change the folder later.
 */
class FolderMover(private val dao: GameFileDao) {

    /** How far along the move is, for the progress line on screen. */
    data class Progress(val done: Int, val total: Int, val current: String)

    /**
     * Moves everything in [from] (iwads/, mods/, saves/, configs/ and anything else) into [to],
     * keeping the same layout, then points every library
     * row at its file's new place. Returns how many files moved.
     *
     * Each file is moved on its own:
     *  - On the same storage (internal to internal) a move is just a rename: instant.
     *  - Between storages (internal to SD card) a rename is impossible, so the file is copied
     *    and the original deleted only once the copy is complete. If the move is interrupted,
     *    every file is still in one place or the other, never lost. Running the wizard again
     *    finishes the job.
     *  - A file that already exists at the destination is kept, and the old copy is left
     *    alone (we never overwrite something in your folder).
     */
    suspend fun move(from: File, to: File, onProgress: (Progress) -> Unit = {}): Int {
        if (from.absolutePath == to.absolutePath) return 0
        // Moving a folder into itself (or the other way round) would chase its own tail.
        require(!to.startsWith(from) && !from.startsWith(to)) {
            "Pick a folder that isn't inside the current one (or the other way round)."
        }
        // Everything in the folder: our four subfolders, and any game files you keep in folders
        // of your own in there (the scan finds those too).
        val files = from.walkTopDown().filter { it.isFile && !it.name.endsWith(".partial") }.toList()
        val moved = mutableMapOf<String, String>()  // old path -> new path
        files.forEachIndexed { i, file ->
            onProgress(Progress(i, files.size, file.name))
            val target = File(FolderPaths.rebase(file.absolutePath, from.absolutePath, to.absolutePath))
            if (target.exists()) return@forEachIndexed
            target.parentFile?.mkdirs()
            if (!file.renameTo(target)) {
                // Different storage: copy to a temporary name, then rename (instant) and delete.
                val partial = File(target.parentFile, target.name + ".partial")
                file.copyTo(partial, overwrite = true)
                if (!partial.renameTo(target)) error("could not move ${file.name}")
                file.delete()
            }
            moved[file.absolutePath] = target.absolutePath
        }
        onProgress(Progress(files.size, files.size, ""))

        // The library stores each file's full path, so rewrite the ones that moved.
        for (row in dao.all()) {
            val newPath = moved[row.path] ?: continue
            dao.update(row.copy(path = newPath))
        }
        // Tidy up the empty folders left behind (delete() only works on empty ones).
        from.walkBottomUp().filter { it.isDirectory && it != from }.forEach { it.delete() }
        return moved.size
    }
}
