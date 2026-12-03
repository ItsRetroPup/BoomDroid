package io.github.itsretropup.boomdroid.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Checks vkQuake's command line and how a Quake folder is recognised (see VkQuake). */
class VkQuakeTest {

    @get:Rule val temp = TemporaryFolder()

    @Test fun commandLine() = assertEquals(
        listOf(
            "vkquake", "-basedir", "/b/iwads/Quake", "-userdir", "/b/saves/vkquake/p1",
            "-fullscreen", "-width", "1920", "-height", "1080", "+map", "e1m1",
        ),
        VkQuake.arguments("/b/iwads/Quake", "/b/saves/vkquake/p1", 1920, 1080, extra = listOf("+map", "e1m1")),
    )

    /** Quake is a folder with id1/pak0.pak inside; Steam and GOG spell it in any capitals. */
    @Test fun recognisesAQuakeFolder() {
        val quake = temp.newFolder("Quake")
        File(quake, "ID1").mkdirs()
        File(quake, "ID1/PAK0.PAK").writeText("")
        assertTrue(VkQuake.isQuakeFolder(quake))
        assertFalse(VkQuake.isQuakeFolder(temp.newFolder("Empty")))
    }
}
