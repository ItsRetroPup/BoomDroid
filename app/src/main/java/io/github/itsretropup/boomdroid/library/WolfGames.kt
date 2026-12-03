package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.engine.Engine
import java.io.File

/**
 * Recognises the Wolfenstein 3D engine games (Wolfenstein 3D, Spear of Destiny, Noah's Ark).
 * Plain Kotlin with no Android code, so WolfGamesTest can check it on a computer.
 *
 * These games have no single main file. Each is a set of eight files that share one ending:
 * Wolfenstein 3D is AUDIOHED.WL6, AUDIOT.WL6, GAMEMAPS.WL6, MAPHEAD.WL6, VGADICT.WL6,
 * VGAGRAPH.WL6, VGAHEAD.WL6 and VSWAP.WL6. The ending says which game it is, and ECWolf picks the
 * game the same way (its --data option takes the ending). So we look for VSWAP.<ending> (the
 * pictures and sounds) with GAMEMAPS.<ending> (the levels) beside it: with both there, it's a
 * real game and not a stray file.
 */
object WolfGames {

    /** VSWAP.WL6 -> Wolfenstein 3D, and so on: each Wolfenstein game's [KnownGame.fileName]. */
    private val byName: Map<String, KnownGame> =
        KnownGame.entries.filter { Engine.ECWOLF in it.engines }.associateBy { it.fileName.uppercase() }

    /** Whether [name] is the file we recognise a Wolfenstein game by (VSWAP.WL6, VSWAP.SOD...). */
    fun isMarkerName(name: String): Boolean = name.uppercase() in byName

    /** The game ending of a marker file, as ECWolf's --data wants it: VSWAP.WL6 -> "wl6". */
    fun dataExtension(file: File): String = file.extension.lowercase()

    /**
     * Which game [file] is, or null. It must be a VSWAP file with its GAMEMAPS beside it.
     * (Android's shared storage doesn't care about capitals, but a computer's might, hence
     * the comparison ignoring case.)
     */
    fun identify(file: File): KnownGame? {
        val game = byName[file.name.uppercase()] ?: return null
        val maps = "GAMEMAPS." + file.extension
        val siblings = file.parentFile?.list().orEmpty()
        return game.takeIf { siblings.any { it.equals(maps, ignoreCase = true) } }
    }
}
