package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.library.db.GameFile

/** What the game list shows for one game. */
sealed interface EntryState {
    /** Freedoom: ships inside the APK. */
    data object Bundled : EntryState
    /** You imported this game's IWAD and its engine is ready. */
    data class Ready(val file: GameFile) : EntryState
    /** Imported, but its engine arrives in a later milestone (Heretic and Hexen). */
    data class NeedsEngine(val file: GameFile) : EntryState
    /** Not imported yet. */
    data object Locked : EntryState
}

data class LibraryEntry(val game: KnownGame, val state: EntryState)

/**
 * Turns the database rows into the game list: one entry per known game, in the order of
 * [KnownGame]. A plain function with no Android code in it, so it's easy to unit test.
 */
fun buildLibrary(files: List<GameFile>): List<LibraryEntry> =
    KnownGame.entries.map { game ->
        // If you imported two copies of a game (say, two versions of doom2.wad), use the newest.
        val file = files
            .filter { it.kind == FileKind.IWAD && it.game == game }
            .maxByOrNull { it.importedAt }
        val state = when {
            game.bundled -> EntryState.Bundled
            file == null -> EntryState.Locked
            game.engine == Engine.UZDOOM -> EntryState.NeedsEngine(file)
            else -> EntryState.Ready(file)
        }
        LibraryEntry(game, state)
    }

/** The imported mods (anything that isn't an IWAD). */
fun mods(files: List<GameFile>): List<GameFile> = files.filter { it.kind != FileKind.IWAD }
