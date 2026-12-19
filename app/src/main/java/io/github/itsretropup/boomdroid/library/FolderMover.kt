package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.engine.Engine
import java.io.File

/**
 * Moves the BoomDroid folder's contents to a new folder, when you change it in Settings.
 *
 * Only BoomDroid's own subfolders (iwads, mods, saves, configs, art) are moved. Anything else
 * you keep in the old folder is left alone, because it isn't ours to move.
 *
 * Each file is moved one at a time:
 *  - On the same storage (internal to internal), File.renameTo just changes the file's address.
 *    That is instant, however big the file is.
 *  - Between storages (internal to SD card), renaming can't work, so the file is copied to a
 *    temporary ".partial" name, renamed once complete, and only THEN is the original deleted.
 *    If the copy is cut short, the original is still there.
 *  - If the new folder already has a file with the same name, the new folder's copy wins and
 *    the old one is left where it was. Nothing is ever overwritten.
 *
 * Call it from a background thread: copying to an SD card can take a while.
 */
object FolderMover {

    /** Why [from] can't be swapped for [to], in words for the screen, or null if it's fine. */
    fun problem(from: File, to: File): String? {
        // canonicalFile turns a path into its one true spelling ("a/./b/../c" becomes "a/c"),
        // so two different spellings of the same folder compare as equal.
        val old = from.canonicalFile.path
        val new = to.canonicalFile.path
        return when {
            old == new -> "That's already your BoomDroid folder."
            new.startsWith("$old/") -> "The new folder can't be inside your current BoomDroid folder."
            old.startsWith("$new/") -> "The new folder can't contain your current BoomDroid folder."
            else -> null
        }
    }

    /** What [move] did: how many files moved, and how many were left behind because the new folder had them already. */
    data class Result(val moved: Int, val skipped: Int)

    /**
     * Moves everything from [from] to [to]. [onProgress] is told "done of total" after each file,
     * so the screen can show how far along it is.
     */
    fun move(from: File, to: File, onProgress: (done: Int, total: Int) -> Unit): Result {
        val result = moveFolders(from, to, DataFolder.SUBFOLDERS, onProgress)
        // The launch shortcuts aren't moved: BoomDroid writes them again in the new folder after
        // the next scan. The old ones are removed so a frontend doesn't list both.
        Shortcuts.clear(File(from, CustomFolders.Kind.SHORTCUTS.defaultName))
        from.delete()  // only succeeds if nothing is left in it at all
        return result
    }

    /**
     * Moves your saves from one saves folder to another, when you change it in Settings. Only
     * the engines' own folders (chocolate-doom/, uzdoom/, raze/...) move: a folder you picked
     * for syncing may hold other things that aren't ours. The old folder itself is left in
     * place even if it ends up empty, because your sync app may still be watching it.
     */
    fun moveSaves(from: File, to: File, onProgress: (done: Int, total: Int) -> Unit): Result =
        moveFolders(from, to, Engine.entries.map { it.folder }, onProgress)

    /** Moves the files in [names] (folders inside [from]) to the same places inside [to]. */
    private fun moveFolders(from: File, to: File, names: List<String>, onProgress: (done: Int, total: Int) -> Unit): Result {
        // walkTopDown visits a folder and everything inside it, at any depth.
        val files = names
            .flatMap { name -> File(from, name).walkTopDown().filter { it.isFile }.toList() }
            .filterNot { it.name.endsWith(".partial") }  // half-finished copies from before: not worth moving
        var moved = 0
        var skipped = 0
        files.forEachIndexed { index, source ->
            val target = File(to, source.relativeTo(from).path)
            if (target.exists()) {
                skipped++
            } else {
                target.parentFile?.mkdirs()
                if (!source.renameTo(target)) copyThenDelete(source, target)
                moved++
            }
            onProgress(index + 1, files.size)
        }
        // Tidy up the old folder: remove the folders that are now empty, deepest first
        // (walkBottomUp), so a folder's insides go before the folder itself. A folder that
        // still has something in it simply refuses to be deleted, which is what we want.
        for (name in names) {
            File(from, name).walkBottomUp().filter { it.isDirectory }.forEach { it.delete() }
        }
        return Result(moved, skipped)
    }

    private fun copyThenDelete(source: File, target: File) {
        val partial = File(target.parentFile, "${target.name}.partial")
        source.inputStream().use { input -> partial.outputStream().use { output -> input.copyTo(output) } }
        if (!partial.renameTo(target)) {
            partial.delete()
            error("Couldn't save ${target.path}")
        }
        // Keep the original's date, so a moved file looks the same as before (tools that sort or
        // compare by date, such as a file manager, aren't confused).
        target.setLastModified(source.lastModified())
        source.delete()
    }
}
