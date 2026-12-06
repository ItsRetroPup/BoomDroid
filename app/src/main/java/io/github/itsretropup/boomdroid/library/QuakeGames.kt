package io.github.itsretropup.boomdroid.library

import java.io.File

/**
 * Recognises Quake and its add-ons. Plain Kotlin with no Android code, so QuakeGamesTest can
 * check it on a computer.
 *
 * A Quake install is a folder of "game folders", each holding one or more PAK files (Quake's
 * archives of maps, models and sounds):
 *
 *     Quake/id1/pak0.pak        Quake itself (episode 1; the shareware is only this)
 *     Quake/id1/pak1.pak        episodes 2 to 4: only in the full game
 *     Quake/hipnotic/pak0.pak   Scourge of Armagon (mission pack 1)
 *     Quake/rogue/pak0.pak      Dissolution of Eternity (mission pack 2)
 *
 * Steam and GOG also ship the 2021 Enhanced edition in Quake/rerelease/, with its own id1/ and
 * QuakeEX.kpf (its menus and translations) beside it, plus the new add-ons dopa/ (Dimension of
 * the Past) and mg1/ (Dimension of the Machine).
 *
 * So we look for pak0.pak and decide by the folder it's in. An add-on is only listed when its
 * Quake is beside it, because vkQuake plays an add-on on top of id1/.
 */
object QuakeGames {

    /** Quake's own folder name (any capitals, as on a Windows disc). */
    private const val BASE = "id1"

    /** The add-on folders, and the game each one is. */
    private val ADDONS = mapOf(
        "hipnotic" to KnownGame.QUAKE_SCOURGE,
        "rogue" to KnownGame.QUAKE_DISSOLUTION,
        "dopa" to KnownGame.QUAKE_DOPA,
        "mg1" to KnownGame.QUAKE_MG1,
    )

    /** Add-ons that only come with the 2021 edition (they need its id1/). */
    private val ONLY_2021 = setOf(KnownGame.QUAKE_DOPA, KnownGame.QUAKE_MG1)

    /** Whether [name] is the file we recognise every Quake game by. */
    fun isMarkerName(name: String): Boolean = name.equals("pak0.pak", ignoreCase = true)

    /** Whether this pak0.pak path is a Quake game's (its folder is id1 or a known add-on). */
    fun isMarkerPath(path: String): Boolean {
        val parts = path.split('/')
        if (parts.size < 2 || !isMarkerName(parts.last())) return false
        val folder = parts[parts.size - 2].lowercase()
        return folder == BASE || folder in ADDONS
    }

    private fun child(dir: File?, name: String): File? =
        dir?.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) }

    /**
     * How we tell LibreQuake from Quake: both have id1/pak0.pak and pak1.pak, but only
     * LibreQuake's id1/docs/ has this file (it's in every LibreQuake release zip).
     */
    private const val LIBREQUAKE_DOC = "README-IMPORTANT-LICENCE-INFO"

    /**
     * The file older BoomDroid versions wrote beside id1/ when they copied in the LibreQuake that
     * used to come with the app. Still checked, so a copy made back then keeps its name.
     */
    const val LIBREQUAKE_STAMP = ".boomdroid-librequake"

    /** Whether the game folder [id1] (and the folder above it) is LibreQuake's. */
    private fun isLibreQuake(id1: File, quakeFolder: File?): Boolean =
        child(quakeFolder, LIBREQUAKE_STAMP)?.isFile == true ||
            child(child(id1, "docs"), LIBREQUAKE_DOC)?.isFile == true

    /** The 2021 edition keeps QuakeEX.kpf beside its id1/. */
    private fun is2021(quakeFolder: File?): Boolean = child(quakeFolder, "QuakeEX.kpf")?.isFile == true

    /** Which Quake game [file] (a pak0.pak) is, or null. */
    fun identify(file: File): KnownGame? {
        if (!isMarkerName(file.name)) return null
        val gameDir = file.parentFile ?: return null
        val quakeFolder = gameDir.parentFile
        val folder = gameDir.name.lowercase()
        if (folder == BASE) {
            return when {
                isLibreQuake(gameDir, quakeFolder) -> KnownGame.LIBREQUAKE
                is2021(quakeFolder) -> KnownGame.QUAKE_2021
                child(gameDir, "pak1.pak")?.isFile == true -> KnownGame.QUAKE
                else -> KnownGame.QUAKE_SHAREWARE
            }
        }
        val addon = ADDONS[folder] ?: return null
        // The add-on plays on top of a full Quake in the same place: not the shareware.
        val base = child(child(quakeFolder, BASE), "pak0.pak")?.let(::identify) ?: return null
        if (base == KnownGame.QUAKE_SHAREWARE || base == KnownGame.LIBREQUAKE) return null
        if (addon in ONLY_2021 && base != KnownGame.QUAKE_2021) return null
        return addon
    }

    /** The folder vkQuake's -basedir wants for [file]: the one holding id1/. */
    fun quakeFolder(file: File): File? = file.parentFile?.parentFile

    /** For an add-on, the folder name vkQuake's -game wants ("hipnotic"); null for Quake itself. */
    fun gameFolderArg(file: File): String? =
        file.parentFile?.name?.takeUnless { it.equals(BASE, ignoreCase = true) }

    /** Folders beside id1/ that are never mods: Quake itself, the add-ons, the 2021 edition's own. */
    private val NOT_MODS = setOf(BASE, "rerelease") + ADDONS.keys

    /** Whether [dir] looks like a Quake mod: it has PAK or PK3 archives, game code, or maps. */
    private fun looksLikeMod(dir: File): Boolean = dir.listFiles().orEmpty().any {
        val name = it.name.lowercase()
        (it.isFile && (name.endsWith(".pak") || name.endsWith(".pk3") || name == "progs.dat" || name == "qwprogs.dat")) ||
            (it.isDirectory && name == "maps")
    }

    /**
     * The mod folders in [quakeFolder] (the one holding id1/), by name. A Quake mod is a folder
     * beside id1/, like Arcane Dimensions in Quake/ad/. Only one can play at a time, which is
     * why Quake's Mods step is a pick-one list.
     */
    fun modFolders(quakeFolder: File): List<String> =
        quakeFolder.listFiles().orEmpty()
            .filter { it.isDirectory && it.name.lowercase() !in NOT_MODS && looksLikeMod(it) }
            .map { it.name }
            .sortedBy { it.lowercase() }

    /**
     * The maps you can start on in game folder [gameDir]: the loose .bsp files in maps/, by name
     * without the ending ("start", "e1m1"). Maps packed inside a PAK aren't listed: you can still
     * type "+map name" in the extra arguments.
     */
    fun maps(gameDir: File): List<String> =
        child(gameDir, "maps")?.listFiles().orEmpty()
            .filter { it.isFile && it.name.lowercase().endsWith(".bsp") }
            .map { it.name.dropLast(4) }
            .sortedBy { it.lowercase() }
}
