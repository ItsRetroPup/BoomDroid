package io.github.itsretropup.boomdroid.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import io.github.itsretropup.boomdroid.library.db.GameFile
import io.github.itsretropup.boomdroid.library.db.GameFileDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/** What happened to one picked file. The UI turns these into messages. */
sealed interface ImportResult {
    val name: String
    data class Imported(val file: GameFile) : ImportResult { override val name get() = file.displayName }
    data class AlreadyImported(override val name: String, val existing: GameFile) : ImportResult
    data class UnknownIwad(override val name: String) : ImportResult
    data class NotAGameFile(override val name: String) : ImportResult
    data class Failed(override val name: String, val reason: String) : ImportResult
}

/**
 * Copies files the player picked into BoomDroid's storage and records them in the database.
 *
 * The file picker doesn't give us a file *path*. It gives a content [Uri], a kind of ticket
 * that lets us read that one file through Android's ContentResolver, wherever it really is
 * (SD card, Downloads, a cloud drive...). The ticket can stop working later (after a reboot,
 * or if the file moves), so we copy the file into our own folder straight away. That's also
 * what the C engines need: a real file they can open with fopen().
 */
class Importer(private val context: Context, private val dao: GameFileDao) {

    suspend fun import(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val name = displayName(uri) ?: "imported-file"
        try {
            val storage = Storage(context)
            // 1. Copy to a temporary file, working out its SHA-1 fingerprint on the way.
            val temp = File(storage.root, "import.partial")
            val sha1 = copyAndHash(uri, temp)

            // 2. Already have exactly this file (maybe under another name)? Skip it.
            dao.findBySha1(sha1)?.let { existing ->
                temp.delete()
                return@withContext ImportResult.AlreadyImported(name, existing)
            }

            // 3. Look inside it.
            val info = WadInspector.inspect(temp)
            val folder = when (info.kind) {
                FileKind.IWAD -> if (info.game != null) storage.iwads else null
                FileKind.PWAD, FileKind.PK3, FileKind.DEH -> storage.mods
                FileKind.UNKNOWN -> null
            }
            if (folder == null) {
                temp.delete()
                return@withContext if (info.kind == FileKind.IWAD) {
                    ImportResult.UnknownIwad(name)
                } else {
                    ImportResult.NotAGameFile(name)
                }
            }

            // 4. Move it into place (same folder tree, so renaming is instant) and record it.
            val target = uniqueFile(folder, name)
            if (!temp.renameTo(target)) error("could not save the file")
            val row = GameFile(
                displayName = name,
                path = target.absolutePath,
                kind = info.kind,
                game = info.game,
                sizeBytes = target.length(),
                sha1 = sha1,
                importedAt = System.currentTimeMillis(),
            )
            ImportResult.Imported(row.copy(id = dao.insert(row)))
        } catch (e: Exception) {
            ImportResult.Failed(name, e.message ?: e.toString())
        }
    }

    /** Asks the ContentResolver for the file's name, e.g. "DOOM2.WAD". */
    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }

    /**
     * Copies [uri] into [target] in 64 KB chunks. Each chunk also goes into the SHA-1
     * calculator, so we get the fingerprint without reading the file a second time.
     */
    private fun copyAndHash(uri: Uri, target: File): String {
        val sha1 = MessageDigest.getInstance("SHA-1")
        val input = context.contentResolver.openInputStream(uri) ?: error("could not open the file")
        input.use {
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    sha1.update(buffer, 0, count)
                    output.write(buffer, 0, count)
                }
            }
        }
        return sha1.digest().joinToString("") { "%02x".format(it) }
    }

    /** "doom2.wad", or "doom2 (2).wad" if that name is taken. */
    private fun uniqueFile(folder: File, name: String): File {
        // Keep only safe characters, so a strange name can't point outside our folder.
        val safe = name.replace(Regex("[^A-Za-z0-9._ ()-]"), "_").ifBlank { "file" }
        var candidate = File(folder, safe)
        var n = 2
        while (candidate.exists()) {
            candidate = File(folder, "${safe.substringBeforeLast('.')} ($n).${safe.substringAfterLast('.', "wad")}")
            n++
        }
        return candidate
    }
}
