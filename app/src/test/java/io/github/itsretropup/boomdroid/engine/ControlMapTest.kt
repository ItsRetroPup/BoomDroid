package io.github.itsretropup.boomdroid.engine

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlMapTest {

    @Test
    fun defaultsMatchTheLayoutBoomDroidAlwaysHad() {
        val commands = ControlMap.DEFAULT.uzdoomCommands()
        for (line in listOf(
            "bind pad_a +attack", "bind rtrigger +attack", "bind ltrigger +speed", "bind pad_b +use",
            "bind pad_x +jump", "bind pad_y togglemap", "bind lshoulder weapprev", "bind rshoulder weapnext",
            "bind pad_start menu_main", "unbind pad_back",
        )) assertTrue(line, line in commands)

        val chocolate = ControlMap.DEFAULT.chocolateSettings()
        assertEquals("22", chocolate["joystick_physical_button0"])  // fire = right trigger
        assertEquals("1", chocolate["joystick_physical_button1"])   // use = B
        assertEquals("21", chocolate["joystick_physical_button2"])  // run = left trigger
        assertEquals("6", chocolate["joystick_physical_button3"])   // menu = Start
        assertEquals("3", chocolate["joystick_physical_button4"])   // automap = Y
        assertEquals("9", chocolate["joystick_physical_button5"])
        assertEquals("10", chocolate["joystick_physical_button6"])
    }

    @Test
    fun givingAButtonAwayMakesTheTwoJobsSwap() {
        val map = ControlMap.DEFAULT.with(PadAction.USE, PadButton.Y)  // Y did the automap, B did Use
        assertEquals(PadButton.Y, map[PadAction.USE])
        assertEquals(PadButton.B, map[PadAction.AUTOMAP])
        // Still one job per button.
        assertEquals(map.buttons.size, map.buttons.values.toSet().size)
    }

    @Test
    fun aClearedJobTakingAnotherJobsButtonLeavesThatJobWithAFreeButton() {
        val map = ControlMap.DEFAULT.with(PadAction.JUMP, null).with(PadAction.JUMP, PadButton.Y)
        assertEquals(PadButton.Y, map[PadAction.JUMP])
        val automap = map[PadAction.AUTOMAP]
        assertTrue(automap != null && automap != PadButton.Y)
        assertEquals(map.buttons.size, map.buttons.values.toSet().size)
    }

    @Test
    fun onlyTheExtraJobsCanBeCleared() {
        assertNull(ControlMap.DEFAULT.with(PadAction.JUMP, null)[PadAction.JUMP])
        assertNull(ControlMap.DEFAULT.with(PadAction.ALT_FIRE, null)[PadAction.ALT_FIRE])
        assertEquals(PadButton.B, ControlMap.DEFAULT.with(PadAction.USE, null)[PadAction.USE])
    }

    @Test
    fun aMovedJobFreesItsOldButtonInUzdoom() {
        val commands = ControlMap.DEFAULT.with(PadAction.RUN, PadButton.A).uzdoomCommands()
        assertTrue("unbind pad_a" in commands)
        assertTrue("bind pad_a +speed" in commands)
        assertFalse("bind pad_a +attack" in commands)
    }

    @Test
    fun theLayoutSurvivesASaveAndLoadAndPlainBuildsStayUntouched() {
        val folder = Files.createTempDirectory("boomdroid").toFile()
        assertFalse(ControlStore.isCustom(folder))
        assertNull(ControlStore.loadIfCustom(folder))
        val map = ControlMap.DEFAULT.with(PadAction.FIRE, PadButton.RB)
        ControlStore.save(folder, map)
        assertTrue(ControlStore.isCustom(folder))
        assertEquals(map, ControlStore.load(folder))
        // A damaged file falls back to the defaults instead of crashing.
        ControlStore.file(folder).writeText("{ nope")
        assertEquals(ControlMap.DEFAULT, ControlStore.load(folder))
    }
}
