package io.github.itsretropup.boomdroid.ui

import android.content.Context
import io.github.itsretropup.boomdroid.library.Art
import io.github.itsretropup.boomdroid.library.ArtSource
import io.github.itsretropup.boomdroid.library.FoundGame
import io.github.itsretropup.boomdroid.library.FreedoomSetting
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.Library
import io.github.itsretropup.boomdroid.library.ModFile
import io.github.itsretropup.boomdroid.library.Mods
import io.github.itsretropup.boomdroid.library.Profile
import io.github.itsretropup.boomdroid.library.ProfileBook
import io.github.itsretropup.boomdroid.library.ProfileStore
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
    /** The "Show Freedoom" switch in Settings. Off hides Freedoom's games and profiles. */
    val showFreedoom: Boolean = true,
    /** The "Show LibreQuake" switch in Settings. */
    val showLibreQuake: Boolean = true,
) {
    /** The games to offer: all of them, or all but Freedoom when it's switched off. */
    val visibleGames: List<FoundGame> get() = games.filter { FreedoomSetting.visible(it.game, showFreedoom, showLibreQuake) }

    /** The profiles to show as cards, in the same way. */
    val visibleProfiles: List<Profile> get() = book.profiles.filter { FreedoomSetting.visible(it.game, showFreedoom, showLibreQuake) }

    /** The mods by their path inside mods/, the key profiles use. */
    val modsByPath: Map<String, ModFile> = mods.associateBy { it.path }

    /** The game file for [game], or null if it isn't in iwads/ any more. */
    fun iwad(game: KnownGame): File? = games.firstOrNull { it.game == game }?.file

    /** The mods in [game]'s own folder. */
    fun modsFor(game: KnownGame): List<ModFile> = mods.filter { it.game == game }

    /** Mods sitting straight in mods/, not in any game's folder yet. */
    val looseMods: List<ModFile> get() = mods.filter { it.game == null }

    companion object {
        /**
         * Scans the folder and loads the profiles (old files are brought up to date and saved
         * straight away). Call from a background thread.
         */
        fun load(context: Context, folder: File): AppData {
            val games = Library.scan(context, folder)
            // Each game you have gets its mods folder, so it's there ready when you copy files in.
            for (found in games) Mods.folderFor(folder, found.game).mkdirs()
            val mods = Mods.scan(folder)
            val saved = ProfileStore.load(folder)
            val book = saved.migrated()
            if (book != saved) ProfileStore.save(folder, book)
            // Launch shortcuts for other apps (see Shortcuts): make sure they exist from the first
            // start after an update, not only after the next profile change.
            runCatching { io.github.itsretropup.boomdroid.library.Shortcuts.sync(folder, book.profiles) }
            val art = games.mapNotNull { found -> Art.find(folder, found.game)?.let { found.game to it } }.toMap()
            return AppData(folder, games, mods, book, art, FreedoomSetting.shown(context), FreedoomSetting.libreQuakeShown(context))
        }
    }
}
