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
}
