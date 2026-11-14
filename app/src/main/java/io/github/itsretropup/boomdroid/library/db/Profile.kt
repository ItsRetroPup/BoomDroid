package io.github.itsretropup.boomdroid.library.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.library.KnownGame

/**
 * A profile is a saved way to play: one game plus mods, in a chosen order.
 * For example "Doom II + Brutal + music pack": game DOOM2, modIds [7, 3].
 *
 * **Load order matters.** Engines load files one after another, and when two files contain
 * something with the same name (a map, a sprite, a sound), the one loaded *later* wins. So a
 * music pack listed after a map pack replaces that pack's music, and listed before it, the map
 * pack's music wins. [modIds] is that order: the first id loads first.
 *
 * Like [GameFile], this is a Room table. A list can't go in one database column by itself;
 * [Converters] turns it into text like "7,3" and back.
 */
@Entity(tableName = "profiles")
data class Profile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val game: KnownGame,
    /** [GameFile.id]s of the mods, in load order. */
    val modIds: List<Long>,
    val createdAt: Long,
    /**
     * The engine the player chose for this profile, or null for "Automatic" (see
     * [io.github.itsretropup.boomdroid.engine.CommandLine.engineFor]). Room saves an enum as
     * its name, like "UZDOOM". Added in database version 3; older profiles get null.
     */
    val engine: Engine? = null,
) {
    // The functions below never change this profile: data classes are best kept read-only.
    // Each returns a changed *copy*, which the caller then saves.

    /** Moves the mod at [index] up (by = -1) or down (by = +1). Out-of-range moves do nothing. */
    fun moved(index: Int, by: Int): Profile {
        val target = index + by
        if (index !in modIds.indices || target !in modIds.indices) return this
        val list = modIds.toMutableList()
        list.add(target, list.removeAt(index))
        return copy(modIds = list)
    }

    /** Adds a mod at the end, so it loads last (and wins any clashes). */
    fun withMod(fileId: Long): Profile =
        if (fileId in modIds) this else copy(modIds = modIds + fileId)

    fun withoutMod(fileId: Long): Profile = copy(modIds = modIds - fileId)

    companion object {
        /** "Profile 1", "Profile 2"... the first number not already used for this game. */
        fun nextName(existing: List<Profile>): String {
            val taken = existing.map { it.name }.toSet()
            return generateSequence(1) { it + 1 }.map { "Profile $it" }.first { it !in taken }
        }

        /** "Doom II mods (copy)", then "(copy 2)", "(copy 3)"... */
        fun copyName(original: String, existing: List<Profile>): String {
            val taken = existing.map { it.name }.toSet()
            return generateSequence(1) { it + 1 }
                .map { n -> if (n == 1) "$original (copy)" else "$original (copy $n)" }
                .first { it !in taken }
        }
    }
}
