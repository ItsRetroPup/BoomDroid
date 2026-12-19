package io.github.itsretropup.boomdroid.library

import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

/**
 * WHY THIS FILE EXISTS (milestone G2)
 *
 * The games BoomDroid can download for you, where from, and how to unpack each one.
 *
 * Every download is a fixed address written here, with the file's exact size and SHA-256
 * fingerprint, checked on the MacBook on 2026-12-19 (the notes are in the project files:
 * notes/g2-download-sources.md). If a server ever sends something else, the fingerprint won't
 * match and [Downloader.fetch] throws it away. Several addresses are mirrors of one file:
 * if the first is down, the next is tried.
 *
 * Alex's rules (2026-12-19): only real standalone games (Freedoom, LibreQuake full, Hacx and
 * the official shareware). Nothing is bundled in the APK, and BoomDroid never hosts a copy:
 * it fetches the original archive from where its makers (or the long-standing archives that
 * keep it) put it.
 *
 * Old shareware comes in 1990s DOS installers, so each download says how to get the game out:
 *  - Freedoom, LibreQuake, Hacx, Wolfenstein (ECWolf's zip of id's v1.4 shareware): ordinary zips.
 *  - Doom: a zip split in two parts (DOOMS_19.1 + .2) behind a small DOS program. Joined
 *    together, the zip inside reads as normal once we skip the program ([Downloader.unzipEmbedded]).
 *  - Duke Nukem 3D: the same idea, one part (DN3DSW13.SHR).
 *  - Quake: an LHA archive behind a DOS program (resource.1), see [Lha].
 */
object GameDownloads {

    private val IDGAMES = listOf("https://youfailit.net/pub/idgames/", "https://ftpmirror1.infania.net/pub/idgames/", "https://www.gamers.org/pub/idgames/")
    private fun idgames(path: String) = IDGAMES.map { it + path }

    /**
     * One download.
     *
     * @param rows the Games screen rows (CatalogEntry ids) it gives you. Freedoom's zip has both
     *   Freedoom 1 and Freedoom 2, so Download on either row fetches both.
     * @param install takes the game files out of the downloaded [archive] into [staging] (a folder
     *   with the same layout as iwads/), using [work] for anything in between.
     */
    class GameDownload(
        val id: String,
        val title: String,
        val urls: List<String>,
        val bytes: Long,
        val sha256: String,
        val rows: List<String>,
        val install: (archive: File, staging: File, work: File) -> Unit,
    )

    val all: List<GameDownload> = listOf(
        GameDownload(
            "freedoom", "Freedoom",
            listOf("https://github.com/freedoom/freedoom/releases/download/v0.13.0/freedoom-0.13.0.zip"),
            24_143_781, "3f9b264f3e3ce503b4fb7f6bdcb1f419d93c7b546f4df3e874dd878db9688f59",
            rows = listOf("FREEDOOM1", "FREEDOOM2"),
        ) { archive, staging, _ ->
            Downloader.unzipInto(archive, staging) { name -> name.substringAfterLast('/').lowercase().takeIf { it == "freedoom1.wad" || it == "freedoom2.wad" } }
        },
        GameDownload(
            "librequake", "LibreQuake",
            listOf("https://github.com/lavenderdotpet/LibreQuake/releases/download/v0.09-beta/full.zip"),
            115_678_161, "623e463b35811216244f9ba15e0c45abc1765288650b5e3d36a899b35e4bcf3d",
            rows = listOf("LIBREQUAKE"),
        ) { archive, staging, _ ->
            // full/id1/... becomes LibreQuake/id1/..., the layout BoomDroid's Quake scan looks for.
            Downloader.unzipInto(archive, File(staging, "LibreQuake")) { name -> name.removePrefix("full/").takeIf { it != name && it.startsWith("id1/") } }
        },
        GameDownload(
            "hacx", "Hacx",
            idgames("themes/hacx/hacx12.zip"),
            7_731_658, "70d25e8f4b48906759db32213927859a99b3b045d3291d468357b225d64cbf8b",
            rows = listOf("HACX"),
        ) { archive, staging, _ ->
            Downloader.unzipInto(archive, staging) { name -> "hacx.wad".takeIf { name.equals("HACX.WAD", ignoreCase = true) } }
        },
        GameDownload(
            "doom-shareware", "Doom shareware",
            idgames("idstuff/doom/doom19s.zip"),
            2_450_688, "cacf0142b31ca1af00796b4a0339e07992ac5f21bc3f81e7532fe1b5e1b486e6",
            rows = listOf("DOOM-shareware"),
        ) { archive, staging, work ->
            // The two halves of the DOS installer, glued back together, hold an ordinary zip.
            val joined = File(work, "doom-shareware.exe")
            joinEntries(archive, listOf("DOOMS_19.1", "DOOMS_19.2"), joined)
            Downloader.unzipEmbedded(joined, staging) { name -> "doom1.wad".takeIf { name.equals("DOOM1.WAD", ignoreCase = true) } }
        },
        GameDownload(
            "duke-shareware", "Duke Nukem 3D shareware",
            listOf(
                "https://web.archive.org/web/20240307195715id_/ftp://ftp.3drealms.com/share/3dduke13.zip",
                "https://www.classicdosgames.com/files/games/apogee/3dduke13.zip",
            ),
            5_924_374, "c67efd179022bc6d9bde54f404c707cbcbdc15423c20be72e277bc2bdddf3d0e",
            rows = listOf("DUKE3D-shareware"),
        ) { archive, staging, work ->
            val installer = File(work, "DN3DSW13.SHR")
            joinEntries(archive, listOf("DN3DSW13.SHR"), installer)
            val keep = setOf("DUKE3D.GRP", "DUKE.RTS", "GAME.CON", "USER.CON", "DEFS.CON")
            Downloader.unzipEmbedded(installer, File(staging, "Duke Nukem 3D shareware")) { name ->
                name.substringAfterLast('/').uppercase().takeIf { it in keep }
            }
        },
        GameDownload(
            "wolf3d-shareware", "Wolfenstein 3D shareware",
            // id's shareware v1.4 as a plain zip, from ECWolf's own site (ECWolf is the engine
            // BoomDroid plays Wolfenstein with). The official 3D Realms installer uses Apogee's own
            // archive format, which nothing can unpack.
            listOf("https://maniacsvault.net/ecwolf/files/shareware/wolf3d14.zip"),
            676_348, "23efc1839b9bd91de43fbd036e55aca94271293dd46d176dafd40378b2f94108",
            rows = listOf("WOLF3D_SHAREWARE"),
        ) { archive, staging, _ ->
            Downloader.unzipInto(archive, File(staging, "Wolfenstein 3D shareware")) { name ->
                name.substringAfterLast('/').uppercase().takeIf { it.endsWith(".WL1") }
            }
        },
        GameDownload(
            "quake-shareware", "Quake shareware",
            idgames("idstuff/quake/quake106.zip"),
            9_094_045, "ec6c9d34b1ae0252ac0066045b6611a7919c2a0d78a3a66d9387a8f597553239",
            rows = listOf("QUAKE_SHAREWARE"),
        ) { archive, staging, work ->
            val resource = File(work, "resource.1")
            joinEntries(archive, listOf("resource.1"), resource)
            val pak = Lha.list(resource).firstOrNull { it.name.equals("ID1/PAK0.PAK", ignoreCase = true) }
                ?: throw IOException("PAK0.PAK wasn't in the Quake shareware")
            // Lower case: Quake engines on Android look for "pak0.pak" exactly.
            Lha.extract(resource, pak, File(staging, "Quake shareware/id1/pak0.pak"))
        },
    )

    /** The download for a Games screen row, or null if that game can't be downloaded. */
    fun forRow(rowId: String): GameDownload? = all.firstOrNull { rowId in it.rows }

    /**
     * Writes the zip entries named [names] (any case, anywhere in the zip) one after another
     * into [to]. For Doom's two-part installer that puts the halves back together; for one name
     * it simply takes that file out.
     */
    fun joinEntries(zip: File, names: List<String>, to: File) {
        val parts = mutableMapOf<String, ByteArray>()
        ZipInputStream(zip.inputStream().buffered()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                val short = entry.name.substringAfterLast('/')
                val wanted = names.firstOrNull { it.equals(short, ignoreCase = true) } ?: continue
                parts[wanted] = input.readBytes()
            }
        }
        to.parentFile?.mkdirs()
        to.outputStream().use { out ->
            for (name in names) out.write(parts[name] ?: throw IOException("$name wasn't in ${zip.name}"))
        }
    }

    /**
     * The whole download for one game: fetch, unpack into a staging folder beside iwads/, then
     * move what was unpacked into iwads/. Unpacking somewhere else first means a download that
     * fails halfway never leaves half a game in your library. [folder] is the BoomDroid folder.
     * Returns the files and folders added to iwads/.
     */
    fun downloadAndInstall(
        download: GameDownload,
        folder: File,
        onProgress: (Long, Long) -> Unit,
        cancelled: () -> Boolean,
    ): List<File> {
        val scratch = File(folder, ".downloads").apply { deleteRecursively(); mkdirs() }
        try {
            val archive = Downloader.fetch(download.urls, File(scratch, "${download.id}.zip"), download.sha256, onProgress, cancelled)
            if (cancelled()) throw Downloader.Cancelled()
            val staging = File(scratch, "staging").apply { mkdirs() }
            download.install(archive, staging, File(scratch, "work").apply { mkdirs() })
            val iwads = File(folder, "iwads").apply { mkdirs() }
            val added = mutableListOf<File>()
            for (item in staging.listFiles().orEmpty()) {
                val target = File(iwads, item.name)
                if (target.exists()) target.deleteRecursively()   // a half-finished copy from before
                if (!item.renameTo(target)) {
                    item.copyRecursively(target, overwrite = true)
                }
                added += target
            }
            if (added.isEmpty()) throw IOException("Nothing BoomDroid can play was in the download")
            return added
        } finally {
            scratch.deleteRecursively()
        }
    }
}
