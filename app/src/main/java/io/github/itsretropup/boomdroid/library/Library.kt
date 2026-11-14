package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.library.db.GameFile

/** What the game list shows for one game. */
sealed interface EntryState {
    /** Freedoom: ships inside the APK. */
    data object Bundled : EntryState
    /** You imported this game's IWAD, so it's ready to play. */
    data class Ready(val file: GameFile) : EntryState
    /** Not imported yet. */
    data object Locked : EntryState
}

data class LibraryEntry(val game: KnownGame, val state: EntryState)

/**
 * Turns the database rows into the game list: one entry per known game, in the order of
 * [KnownGame]. A plain function with no Android code in it, so it's easy to unit test.
 * Add-ons (like Duke It Out in D.C.) are left out until you have them: see [KnownGame.addon].
 */
fun buildLibrary(files: List<GameFile>): List<LibraryEntry> =
    KnownGame.entries.mapNotNull { game ->
        // If you imported two copies of a game (say, two versions of doom2.wad), use the newest.
        val file = files
            .filter { it.kind == FileKind.IWAD && it.game == game }
            .maxByOrNull { it.importedAt }
        val state = when {
            game.bundled -> EntryState.Bundled
            file == null -> EntryState.Locked
            else -> EntryState.Ready(file)
        }
        if (game.addon && state == EntryState.Locked) null else LibraryEntry(game, state)
    }

/** The imported mods (anything that isn't an IWAD). */
fun mods(files: List<GameFile>): List<GameFile> = files.filter { it.kind != FileKind.IWAD }
