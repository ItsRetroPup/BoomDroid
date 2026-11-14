package io.github.itsretropup.boomdroid.library

import java.io.File

/**
 * Small path calculations for the data folder. Plain Kotlin with no Android code, so
 * FolderPathsTest can check them on a PC.
 */
object FolderPaths {

    /** The subfolders BoomDroid keeps inside its data folder. */
    val SUBFOLDERS = listOf("iwads", "mods", "saves", "configs", "art")

    /** Folders the scan skips: our own saves, settings and artwork, which are never game files. */
    private val NOT_SCANNED = setOf("saves", "configs", "art")

    /**
     * Turns the folder Android's folder picker returns into a real path the engines can open.
     *
     * The picker answers with a "tree document id" like `primary:Games/BoomDroid` or
     * `1A2B-3C4D:BoomDroid`. The part before the colon names the storage *volume*: `primary`
     * is internal storage, and `1A2B-3C4D` is an SD card's id. The part after it is the
     * folder inside that volume. [volumes] maps each volume name to where it's mounted,
     * e.g. "primary" to "/storage/emulated/0". Returns null for anything else (such as a
     * cloud drive, which has no real path).
     */
    fun pathForTreeId(treeId: String, volumes: Map<String, String>): String? {
        val volume = treeId.substringBefore(':', missingDelimiterValue = "")
        val mount = volumes[volume] ?: return null
        val inside = treeId.substringAfter(':').trim('/')
        return if (inside.isEmpty()) mount else "$mount/$inside"
    }

    /**
     * Where a file that was at [path] under [oldRoot] ends up under [newRoot]: the same place
     * relative to the root. Paths outside [oldRoot] are returned unchanged.
     *   rebase("/old/mods/a.wad", "/old", "/new") = "/new/mods/a.wad"
     */
    fun rebase(path: String, oldRoot: String, newRoot: String): String {
        val old = oldRoot.trimEnd('/')
        if (!path.startsWith("$old/")) return path
        return newRoot.trimEnd('/') + path.substring(old.length)
    }

    /**
     * Should the scan look inside this folder? [relative] is its path inside the data folder,
     * like "mods" or "doom wads/maps". Skips saves/ and configs/ (at the top) and hidden folders
     * (names starting with ".", which Android and other apps use for their own data).
     */
    fun isScannedFolder(relative: String): Boolean {
        val parts = relative.split('/').filter { it.isNotEmpty() }
        if (parts.isEmpty()) return true
        if (parts.first() in NOT_SCANNED) return false
        return parts.none { it.startsWith(".") }
    }

    /** File types the scan considers, by extension (lower case). */
    private val GAME_EXTENSIONS = setOf("wad", "iwad", "pk3", "ipk3", "pk7", "deh", "bex")

    /**
     * Should the scan look at this file? [relative] is its path inside the data folder.
     * Game and mod files by their extension; plain .zip files only inside mods/, because some
     * mods come as .zip but so do lots of things that aren't mods. Our own unfinished copies
     * (".partial") are skipped. The Build games' main files (DUKE3D.GRP, BLOOD.RFF...) count
     * too, wherever they are (see [BuildGames.isCandidateName]).
     */
    fun isScannedFile(relative: String): Boolean {
        val name = relative.substringAfterLast('/')
        val ext = name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        if (ext == "zip") return relative.startsWith("mods/")
        return ext in GAME_EXTENSIONS || BuildGames.isCandidateName(name)
    }

    /**
     * Should a Build mod (.grp) found at [relative] be added? Only inside mods/: the games'
     * own folders hold other .grp files that are part of the game, not mods.
     */
    fun isBuildModPlace(relative: String): Boolean = relative.startsWith("mods/")

    /** The volume root of an app folder like /storage/1A2B-3C4D/Android/data/<app>/files. */
    fun volumeRootOf(appFolder: File): File? {
        val path = appFolder.absolutePath
        val cut = path.indexOf("/Android/")
        return if (cut > 0) File(path.substring(0, cut)) else null
    }
}
