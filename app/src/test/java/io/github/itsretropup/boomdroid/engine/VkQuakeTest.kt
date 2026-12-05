package io.github.itsretropup.boomdroid.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks vkQuake's command line (see VkQuake). */
class VkQuakeTest {

    @Test fun commandLine() = assertEquals(
        listOf(
            "vkquake", "-basedir", "/b/iwads/Quake", "-userdir", "/b/saves/vkquake/p1",
            "-fullscreen", "-width", "1920", "-height", "1080", "+map", "e1m1",
        ),
        VkQuake.arguments("/b/iwads/Quake", "/b/saves/vkquake/p1", 1920, 1080, extra = listOf("+map", "e1m1")),
    )

    /** An add-on plays on top of Quake with -game and its folder's name. */
    @Test fun addonUsesGame() = assertEquals(
        listOf("-game", "hipnotic"),
        VkQuake.arguments("/q", "/s", 1920, 1080, addon = "hipnotic").takeLast(2),
    )

    /** A mod and a start map: -game for the mod, then +map. */
    @Test fun modAndMap() = assertEquals(
        listOf("-game", "ad", "+map", "ad_start"),
        VkQuake.arguments("/q", "/s", 1920, 1080, mod = "ad", startMap = "ad_start").takeLast(4),
    )

    /** A mod on top of a mission pack keeps the pack with its own switch. */
    @Test fun modOnMissionPack() = assertEquals(
        listOf("-hipnotic", "-game", "mymod"),
        VkQuake.arguments("/q", "/s", 1920, 1080, addon = "hipnotic", mod = "mymod").takeLast(3),
    )

    /** The default layout becomes Quake binds, after unbinding every pad button. */
    @Test fun settingsBindTheLayout() {
        val cfg = VkQuake.settings(ButtonMap.defaults(Engine.VKQUAKE, true), alwaysRun = true, smooth = false)
        val lines = cfg.lines()
        assertTrue("unbind ABUTTON" in lines)
        assertTrue("bind RTRIGGER \"+attack\"" in lines)
        assertTrue("bind RSHOULDER \"impulse 10\"" in lines)
        assertTrue(lines.indexOf("unbind RTRIGGER") < lines.indexOf("bind RTRIGGER \"+attack\""))
        assertTrue("cl_alwaysrun 1" in lines && "vid_filter 1" in lines)
    }

    /** Our line goes first in autoexec.cfg, once, and your own lines stay. */
    @Test fun autoexecKeepsYourLines() {
        assertEquals("exec boomdroid.cfg\n", VkQuake.withOurExec(""))
        assertEquals("exec boomdroid.cfg\nfov 110\n", VkQuake.withOurExec("fov 110\n"))
        assertEquals("fov 110\nexec boomdroid.cfg\n", VkQuake.withOurExec("fov 110\nexec boomdroid.cfg\n"))
    }
}
