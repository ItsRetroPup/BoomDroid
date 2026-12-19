package io.github.itsretropup.boomdroid.library

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloaderTest {

    @Test
    fun sha256MatchesTheKnownValueForAbc() {
        val f = Files.createTempFile("abc", ".txt").toFile().apply { writeText("abc") }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Downloader.sha256(f))
        f.delete()
    }

    @Test
    fun unzipKeepsOnlyWhatItIsToldAndRefusesEscapes() {
        val dir = Files.createTempDirectory("dl").toFile()
        val zip = File(dir, "game.zip")
        ZipOutputStream(zip.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("freedoom-0.13.0/freedoom1.wad")); z.write("IWAD".toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("freedoom-0.13.0/README.html")); z.write("hi".toByteArray()); z.closeEntry()
        }
        val out = File(dir, "iwads")
        val written = Downloader.unzipInto(zip, out) { name -> name.substringAfterLast('/').takeIf { it.endsWith(".wad") } }
        assertEquals(listOf("freedoom1.wad"), written.map { it.name })
        assertFalse(File(out, "README.html").exists())

        val evil = File(dir, "evil.zip")
        ZipOutputStream(evil.outputStream()).use { z -> z.putNextEntry(ZipEntry("x.wad")); z.write(1); z.closeEntry() }
        val refused = runCatching { Downloader.unzipInto(evil, out) { "../escaped.wad" } }
        assertTrue(refused.isFailure)
        assertFalse(File(dir, "escaped.wad").exists())
        dir.deleteRecursively()
    }

    @Test
    fun aZipBehindADosProgramIsFoundAndRead() {
        val dir = Files.createTempDirectory("sfx").toFile()
        val zip = File(dir, "inner.zip")
        ZipOutputStream(zip.outputStream()).use { z -> z.putNextEntry(ZipEntry("DOOM1.WAD")); z.write("IWAD".toByteArray()); z.closeEntry() }
        // A fake DOS program in front, with a stray "P" and "PK" to make the search work for it.
        val exe = File(dir, "installer.exe").apply { writeBytes("MZ..P..PK..".toByteArray() + ByteArray(300) + zip.readBytes()) }
        assertEquals(311L, Downloader.firstZipHeader(exe))
        val out = Downloader.unzipEmbedded(exe, File(dir, "out")) { it.lowercase() }
        assertEquals(listOf("doom1.wad"), out.map { it.name })
        assertEquals("IWAD", out[0].readText())
        dir.deleteRecursively()
    }

    @Test
    fun everyDownloadHasAFingerprintAndARowOnTheGamesScreen() {
        val rows = GameCatalog.entries.map { it.id }.toSet()
        for (d in GameDownloads.all) {
            assertEquals(d.id, 64, d.sha256.length)
            assertTrue(d.id, d.urls.all { it.startsWith("https://") })
            for (row in d.rows) assertTrue("${d.id} -> $row", row in rows)
        }
        assertEquals("freedoom", GameDownloads.forRow("FREEDOOM2")?.id)
    }

    @Test
    fun joinEntriesPutsTheHalvesBackTogether() {
        val dir = Files.createTempDirectory("join").toFile()
        val zip = File(dir, "doom19s.zip")
        ZipOutputStream(zip.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("DOOMS_19.2")); z.write("world".toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("DOOMS_19.1")); z.write("hello ".toByteArray()); z.closeEntry()
        }
        val out = File(dir, "joined")
        GameDownloads.joinEntries(zip, listOf("DOOMS_19.1", "DOOMS_19.2"), out)
        assertEquals("hello world", out.readText())
        dir.deleteRecursively()
    }
}
