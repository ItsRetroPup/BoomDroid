package io.github.itsretropup.boomdroid.ui

import io.github.itsretropup.boomdroid.library.Art
import io.github.itsretropup.boomdroid.library.CustomFolders
import io.github.itsretropup.boomdroid.library.ArtSource
import io.github.itsretropup.boomdroid.library.FoundGame
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.Library
import io.github.itsretropup.boomdroid.library.ModFile
import io.github.itsretropup.boomdroid.library.Mods
import io.github.itsretropup.boomdroid.library.ModTidy
import io.github.itsretropup.boomdroid.library.ProfileBook
import io.github.itsretropup.boomdroid.library.ProfileStore
import io.github.itsretropup.boomdroid.library.Shortcuts
import java.io.File

/**
 * Everything the screens show, read from the BoomDroid folder: the games found, the mods
 * found, and your profiles. It's one value, so a rescan swaps it all at once and every
 * screen redraws with the new contents.
 */
data class AppData(
    val folder: File,
    val games: List<FoundGame>,
    val mods: List<ModFile>,
    val book: ProfileBook,
    /** The box art for each game that has some. */
    val art: Map<KnownGame, ArtSource>,
    /** What the one-time tidy of duplicate mods did, on the scan where it ran (null on every other one). */
    val tidied: ModTidy.Result? = null,
) {
    /** The mods by their path inside mods/, the key profiles use. */
    val modsByPath: Map<String, ModFile> = mods.associateBy { it.path }

    /** The game file for [game], or null if it isn't in iwads/ any more. */
    fun iwad(game: KnownGame): File? = games.firstOrNull { it.game == game }?.file

    /** The mods to offer for [game]: all that suit its family, its own folder's first. */
    fun modsFor(game: KnownGame): List<ModFile> = Mods.forGame(mods, game)

    companion object {
        /**
         * Scans the folder and loads the profiles (old files are brought up to date and saved
         * straight away). Call from a background thread.
         *
         * [onTidying] is called if duplicate mods are about to be compared, which can take a
         * while with big ones (see [ModTidy]), so the screen can say so.
         */
        fun load(folder: File, onTidying: () -> Unit = {}): AppData {
            val games = Library.scan(folder)
            // Before the scan, so the list below never shows a copy that's about to go. A tidy that
            // fails mustn't stop BoomDroid from opening: it's simply tried again next time.
            val tidied = runCatching { ModTidy.run(folder, onTidying) }.getOrNull()
            val mods = Mods.scan(folder)
            val saved = ProfileStore.load(folder)
            val book = saved.migrated()
            if (book != saved) ProfileStore.save(folder, book)
            // Launch shortcuts for other apps (see Shortcuts): make sure they exist from the first
            // start after an update, not only after the next profile change.
            runCatching { Shortcuts.sync(CustomFolders.shortcuts(folder), book.profiles) }
            val art = games.mapNotNull { found -> Art.find(folder, found.game)?.let { found.game to it } }.toMap()
            return AppData(folder, games, mods, book, art, tidied)
        }
    }
}
