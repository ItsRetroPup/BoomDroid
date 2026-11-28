package io.github.itsretropup.boomdroid.library

import android.content.Context
import java.io.File

/** A game found in the BoomDroid folder: which game, and its file. */
data class FoundGame(val game: KnownGame, val file: File)

/**
 * The scan that finds your games: everything in iwads/ is opened and identified by
 * [WadInspector]. It only reads each file's small directory, so it's quick enough to run every
 * time BoomDroid comes back to the front (after you copy files over USB, say).
 *
 * Call it from a background thread: it reads files, and the first time it copies Freedoom.
 */
object Library {

    fun scan(context: Context, folder: File): List<FoundGame> {
        val iwads = File(folder, "iwads").apply { mkdirs() }
        for (game in KnownGame.entries.filter { it.bundled }) installBundled(context, iwads, game.fileName)

        val found = iwads.listFiles().orEmpty()
            .filter { it.isFile && !it.name.endsWith(".partial") && !it.name.startsWith(".") }
            .sortedBy { it.name.lowercase() }
            .mapNotNull { file -> runCatching { WadInspector.identify(file) }.getOrNull()?.let { FoundGame(it, file) } }
        // One card per game: if you have two copies of doom2.wad, the first (by name) wins.
        return found.distinctBy { it.game }.sortedBy { it.game.ordinal }
    }

    /** The Freedoom release inside the APK. Must match freedoomVersion in app/build.gradle.kts. */
    private const val FREEDOOM_VERSION = "0.13.0"

    /**
     * Copies a bundled Freedoom WAD out of the APK into iwads/.
     *
     * Why copy? Assets live *inside* the APK, which is a zip file. Kotlin can read them through
     * Android's AssetManager, but the C engines use plain `fopen()`, which needs a real file.
     *
     * Only copied when missing, or when the APK carries a different Freedoom release. A small
     * stamp file (.freedoom1.wad.version) remembers which release was copied. This used to
     * recopy after every app update, which made the first launch after an update sit on a
     * blank screen for half a minute while 57 MB copied (seen on the Thor).
     */
    private fun installBundled(context: Context, iwads: File, fileName: String) {
        val target = File(iwads, fileName)
        val stamp = File(iwads, ".$fileName.version")
        if (target.exists() && stamp.exists() && stamp.readText().trim() == FREEDOOM_VERSION) return
        // A copy from before the stamp existed is kept if it's complete (same size as the APK's).
        if (target.exists() && !stamp.exists() && target.length() == assetLength(context, fileName)) {
            stamp.writeText(FREEDOOM_VERSION)
            return
        }

        // Copy to a temporary name, then rename. Renaming is instant, so if the copy is cut
        // short (app killed, storage full) we never leave half a WAD behind for the engine.
        val partial = File(iwads, "$fileName.partial")
        context.assets.open("freedoom/$fileName").use { input ->
            partial.outputStream().use { output -> input.copyTo(output) }
        }
        target.delete()
        if (!partial.renameTo(target)) error("Could not save $fileName")
        stamp.writeText(FREEDOOM_VERSION)
    }

    /** The size of a bundled WAD inside the APK, by reading it through (only done once). */
    private fun assetLength(context: Context, fileName: String): Long =
        context.assets.open("freedoom/$fileName").use { input ->
            val buffer = ByteArray(1 shl 16)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
            }
            total
        }
}
