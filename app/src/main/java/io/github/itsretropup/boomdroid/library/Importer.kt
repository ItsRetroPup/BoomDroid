package io.github.itsretropup.boomdroid.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

/**
 * "Import a file from this device": copies files you pick with Android's file picker into the
 * BoomDroid folder, so everything lives in one place (and a mod still works if you later
 * delete it from Downloads).
 *
 * A game file (an IWAD such as doom2.wad) goes into iwads/. A mod goes into the folder of the
 * game whose hub you imported it from (mods/doom2/), or straight into mods/ from "Add game".
 * A ZIP that only wraps the real mod (Brutal Doom comes as a ZIP with a .pk3 inside) is
 * unpacked: the .pk3 goes in the mods folder and the ZIP is thrown away. See [Mods.wrappedMods].
 * Anything else is refused with a reason.
 *
 * Why does the picker hand us a Uri (content://...) and not a path? Android's picker can show
 * files from anywhere, even Google Drive, so it gives an address only it can open. We read it
 * through the ContentResolver, which is Android's "open whatever this address points at".
 */
object Importer {

    /** What happened to one picked file. [message] is null when it was copied. */
    data class Outcome(val name: String, val copiedTo: File?, val message: String?)

    /** Call from a background thread: copying a big mod takes a moment. */
    fun copyIn(context: Context, uris: List<Uri>, folder: File, game: KnownGame?): List<Outcome> = uris.flatMap { uri ->
        val name = displayName(context, uri) ?: "imported-${System.currentTimeMillis()}"
        runCatching { importOne(context, uri, name, folder, game) }
            .getOrElse { listOf(Outcome(name, null, "Couldn't copy $name: ${it.message}")) }
    }

    /** One picked file's outcomes: usually one, but a wrapper ZIP gives one per mod inside it. */
    private fun importOne(context: Context, uri: Uri, name: String, folder: File, game: KnownGame?): List<Outcome> {
        val ext = name.substringAfterLast('.', "").lowercase()
        val build = game?.family == GameFamily.BUILD
        val allowed = if (game == null) Mods.EXTENSIONS + Mods.BUILD_EXTENSIONS else Mods.extensionsFor(game.family)
        if (ext !in allowed) {
            return listOf(Outcome(name, null, if (build) "$name isn't a GRP, ZIP, PK3, CON, DEF or MAP file" else "$name isn't a WAD, PK3, PK7, ZIP or DEH file"))
        }

        // Copy to a temporary file first: we can only look inside it (is it a game?) once it's here.
        val temp = File(context.cacheDir, "import.partial")
        val input = context.contentResolver.openInputStream(uri) ?: error("can't open it")
        input.use { source -> temp.outputStream().use { source.copyTo(it) } }

        // Strife's VOICES.WAD belongs beside the game, not among the mods.
        // A Build game's own main file isn't a mod: it comes in with "Add a game folder".
        if (build && BuildGames.match(temp, name)?.exact == true && BuildGames.isMainFileName(name)) {
            temp.delete()
            return listOf(Outcome(name, null, "$name is a game, not a mod. Use \"Add a game folder\" for it"))
        }
        val isGame = ext == "wad" && (name.equals("voices.wad", ignoreCase = true) || WadInspector.identify(temp, name) != null)
        val dir = when {
            isGame -> File(folder, "iwads")
            game != null -> Mods.folderFor(folder, game)
            else -> File(folder, "mods")
        }
        // A ZIP that only wraps the real mod: keep what's inside, not the ZIP (Raze reads
        // Build mods differently, so this is for Doom and Wolfenstein mods only).
        if (!build && ext == "zip" && Mods.wrappedMods(temp).isNotEmpty()) {
            try {
                return Mods.unwrap(temp, dir).map { Outcome(it.name, it, null) }
            } finally {
                temp.delete()
            }
        }
        val target = freeName(dir.apply { mkdirs() }, name)
        // renameTo can't cross storages (app cache -> SD card), so fall back to copying.
        if (!temp.renameTo(target)) {
            temp.copyTo(target)
            temp.delete()
        }
        return listOf(Outcome(name, target, null))
    }

    /** [name] in [dir], or "name (2).wad", "name (3).wad"... if that's taken. Never overwrites. */
    fun freeName(dir: File, name: String): File {
        var file = File(dir, name)
        var n = 2
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        while (file.exists()) {
            file = File(dir, if (ext.isEmpty()) "$base ($n)" else "$base ($n).$ext")
            n++
        }
        return file
    }

    /** The file's name as the picker shows it ("brutalv21.pk3"). */
    private fun displayName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
}
