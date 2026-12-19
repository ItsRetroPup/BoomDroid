package io.github.itsretropup.boomdroid.library

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * WHY THIS FILE EXISTS (milestone G2)
 *
 * Fetches a free game or official shareware from the internet and checks it is exactly the
 * file we expect, before anything is put in your BoomDroid folder.
 *
 * Three steps, each its own function so they can be tested on their own:
 *  1. [fetch]: download to a ".partial" file, telling the screen how far it has got, and
 *     stopping if you press Cancel. If a mirror fails, the next one is tried.
 *  2. [sha256]: the file's fingerprint. If even one byte differs from what we wrote into the
 *     app, the fingerprint is completely different, so a broken or changed download is caught
 *     and thrown away instead of being treated as a game.
 *  3. [unzipInto]: take the game files out of the zip, into a folder in iwads/.
 *
 * Plain Java networking (HttpURLConnection, built into Android), like SteamGridDb.kt, so there's
 * no extra library to add. Everything here blocks, so call it from a background thread.
 */
object Downloader {

    /** Thrown when the download finished but isn't the file we expected. */
    class WrongFile(message: String) : IOException(message)

    /** Thrown when you pressed Cancel. Nothing is left behind. */
    class Cancelled : IOException("Cancelled")

    /**
     * Downloads the first of [urls] that works into [into], then checks its SHA-256 against
     * [sha256]. [onProgress] gets (bytes so far, total bytes or -1 if the server doesn't say).
     * [cancelled] is asked every block; return true to stop.
     *
     * The file is written as [into].partial and only renamed at the end, after the check, so a
     * half-finished or wrong download never sits there under the real name.
     */
    fun fetch(
        urls: List<String>,
        into: File,
        sha256: String,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
        cancelled: () -> Boolean = { false },
    ): File {
        into.parentFile?.mkdirs()
        val partial = File(into.path + ".partial")
        var lastError: Exception? = null
        for (url in urls) {
            try {
                download(url, partial, onProgress, cancelled)
                val got = sha256(partial)
                if (!got.equals(sha256, ignoreCase = true)) {
                    throw WrongFile("The download from ${URL(url).host} wasn't the expected file")
                }
                if (into.exists()) into.delete()
                if (!partial.renameTo(into)) throw IOException("Couldn't save ${into.name}")
                return into
            } catch (e: Cancelled) {
                partial.delete()
                throw e
            } catch (e: Exception) {
                // This mirror failed (no connection, a 404, a wrong file): try the next one.
                partial.delete()
                lastError = e
            }
        }
        throw lastError ?: IOException("No download address")
    }

    private fun download(url: String, to: File, onProgress: (Long, Long) -> Unit, cancelled: () -> Boolean) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true   // GitHub release links redirect to their storage
            setRequestProperty("User-Agent", "BoomDroid")
        }
        try {
            if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode} from ${URL(url).host}")
            val total = connection.contentLengthLong
            var done = 0L
            connection.inputStream.use { input ->
                to.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelled()) throw Cancelled()
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        onProgress(done, total)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    /** The SHA-256 fingerprint of [file], as 64 lowercase hex digits. */
    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Copies the entries of [zip] that [keep] says yes to into [folder], each under the name
     * [keep] gives it (null = skip it). Returns the files written.
     *
     * Why the check on ".."? A zip entry's name is just text, and a broken or hostile zip could
     * name an entry "../../something" to write outside the folder ("zip slip"). We refuse any
     * name that would land outside [folder].
     */
    fun unzipInto(zip: File, folder: File, keep: (String) -> String?): List<File> {
        folder.mkdirs()
        val root = folder.canonicalPath + File.separator
        val written = mutableListOf<File>()
        ZipInputStream(zip.inputStream().buffered()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                if (entry.isDirectory) continue
                val name = keep(entry.name) ?: continue
                val out = File(folder, name)
                if (!out.canonicalPath.startsWith(root)) throw IOException("Unsafe name in the zip: ${entry.name}")
                out.parentFile?.mkdirs()
                out.outputStream().use { input.copyTo(it) }
                written += out
            }
        }
        return written
    }

    /**
     * Like [unzipInto], for a zip with something glued in front of it: a DOS "self-extractor"
     * is a small program followed by an ordinary zip. Every file in a zip starts with the bytes
     * "PK", 3, 4, so we skip ahead to the first of those and read the rest as a zip.
     */
    fun unzipEmbedded(file: File, folder: File, keep: (String) -> String?): List<File> {
        val start = firstZipHeader(file) ?: throw IOException("No zip inside ${file.name}")
        val trimmed = File(file.path + ".zip")
        file.inputStream().use { input ->
            input.skipNBytesCompat(start)
            trimmed.outputStream().use { input.copyTo(it) }
        }
        return try { unzipInto(trimmed, folder, keep) } finally { trimmed.delete() }
    }

    /** Where the first "PK\u0003\u0004" (a zip file header) is in [file], or null. */
    fun firstZipHeader(file: File): Long? {
        file.inputStream().buffered().use { input ->
            var pos = 0L
            var matched = 0
            val signature = intArrayOf(0x50, 0x4B, 0x03, 0x04)
            while (true) {
                val b = input.read()
                if (b < 0) return null
                matched = when {
                    b == signature[matched] -> matched + 1
                    b == signature[0] -> 1
                    else -> 0
                }
                pos++
                if (matched == 4) return pos - 4
            }
        }
    }

    /** InputStream.skipNBytes is Android 13+ only, so: skip until [n] bytes are gone. */
    private fun java.io.InputStream.skipNBytesCompat(n: Long) {
        var left = n
        while (left > 0) {
            val skipped = skip(left)
            if (skipped <= 0) { if (read() < 0) return; left-- } else left -= skipped
        }
    }
}
