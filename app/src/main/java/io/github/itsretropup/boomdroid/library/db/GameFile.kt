package io.github.itsretropup.boomdroid.library.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.itsretropup.boomdroid.library.FileKind
import io.github.itsretropup.boomdroid.library.KnownGame

/**
 * One imported file, as a row in the database.
 *
 * `@Entity` tells Room "make a table from this class": each property becomes a column.
 * Room stores enums (like [FileKind]) by their name, e.g. "IWAD".
 * The unique index on [sha1] means the database itself refuses a second copy of the same
 * file, even if it has a different name.
 */
@Entity(tableName = "game_files", indices = [Index(value = ["sha1"], unique = true)])
data class GameFile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,  // Room picks 1, 2, 3...
    val displayName: String,    // the name the file had when you picked it
    val path: String,           // where we copied it (inside Storage.iwads or Storage.mods)
    val kind: FileKind,
    val game: KnownGame?,       // only for IWADs we recognise
    val sizeBytes: Long,
    val sha1: String,           // fingerprint of the contents, to spot duplicates
    val importedAt: Long,       // milliseconds since 1970, from System.currentTimeMillis()
)
