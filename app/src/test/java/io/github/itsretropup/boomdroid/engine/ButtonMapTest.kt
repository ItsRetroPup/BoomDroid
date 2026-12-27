package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.engine.ButtonMap.PadAction
import io.github.itsretropup.boomdroid.engine.ButtonMap.PadButton
import io.github.itsretropup.boomdroid.library.KnownGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the per-profile button layouts (see the top of ButtonMap.kt). */
class ButtonMapTest {

    @Test
    fun noDefaultPutsTwoActionsOnOneButton() {
        for (engine in Engine.entries) for (alwaysRun in listOf(true, false)) {
            val buttons = ButtonMap.defaults(engine, alwaysRun).values
            assertEquals("$engine", buttons.size, buttons.toSet().size)
        }
    }

    @Test
    fun rtFiresAndAUsesEverywhere() {
        for (engine in Engine.entries) {
            val d = ButtonMap.defaults(engine)
            assertEquals(PadButton.RT, d[PadAction.FIRE])
            // Wolfenstein 3D: Alex approved B for doors there (Wolf plan, Q6). Quake has no use
            // key at all: doors open when you walk into them.
            val use = when (engine) {
                Engine.ECWOLF -> PadButton.B
                Engine.VKQUAKE -> null
                else -> PadButton.A
            }
            assertEquals(use, d[PadAction.USE])
        }
    }

    /** The Quake layout from the plan: X jumps, right stick click swims down, Y shows the scores. */
    @Test
    fun quakeLayout() {
        val q = ButtonMap.defaults(Engine.VKQUAKE)
        assertEquals(PadButton.X, q[PadAction.JUMP])
        assertEquals(PadButton.R_CLICK, q[PadAction.SWIM_DOWN])
        assertEquals(PadButton.Y, q[PadAction.SCORES])
        assertEquals(PadButton.LT, q[PadAction.RUN])
    }

    @Test
    fun alexsTable() {
        val uz = ButtonMap.defaults(Engine.UZDOOM)
        assertEquals(PadButton.B, uz[PadAction.CROUCH])
        assertEquals(PadButton.X, uz[PadAction.JUMP])
        assertEquals(PadButton.LT, uz[PadAction.RUN])
        assertEquals(PadButton.L_CLICK, uz[PadAction.RUN_TOGGLE])
        assertEquals(PadButton.DPAD_DOWN, uz[PadAction.INV_USE])
        assertFalse(PadButton.DPAD_UP in uz.values)   // free to map
        assertFalse(PadButton.R_CLICK in uz.values)
        val raze = ButtonMap.defaults(Engine.RAZE, alwaysRun = true)
        assertEquals(PadButton.DPAD_UP, raze[PadAction.INV_USE])
        assertEquals(PadButton.DPAD_DOWN, raze[PadAction.TURN_AROUND])
        assertEquals(PadButton.R_CLICK, raze[PadAction.CENTER_VIEW])
        assertNull(raze[PadAction.RUN])               // always run: nothing to hold
        assertEquals(PadButton.L_CLICK, ButtonMap.defaults(Engine.RAZE, alwaysRun = false)[PadAction.RUN])
        val choc = ButtonMap.defaults(Engine.CHOCOLATE_DOOM)
        assertFalse(PadButton.B in choc.values)       // Doom has no crouch or jump: B is free
    }

    @Test
    fun aProfileSavesOnlyWhatItChanged() {
        val swapped = ButtonMap.assign(Engine.UZDOOM, true, emptyMap(), PadAction.FIRE, PadButton.LT)
        assertEquals(mapOf("FIRE" to "LT", "RUN" to "RT"), swapped.changes)
        assertEquals(2, ButtonMap.changedCount(Engine.UZDOOM, true, swapped.changes))
    }

    @Test
    fun takingAnotherActionsButtonSwapsThem() {
        val result = ButtonMap.assign(Engine.UZDOOM, true, emptyMap(), PadAction.USE, PadButton.B)
        assertEquals(PadAction.CROUCH, result.swapped)
        assertEquals(PadButton.A, result.swappedTo)
        val layout = ButtonMap.effective(Engine.UZDOOM, true, result.changes)
        assertEquals(PadButton.B, layout[PadAction.USE])
        assertEquals(PadButton.A, layout[PadAction.CROUCH])
    }

    @Test
    fun aFreeButtonNeedsNoSwap() {
        val result = ButtonMap.assign(Engine.UZDOOM, true, emptyMap(), PadAction.AUTOMAP, PadButton.DPAD_UP)
        assertNull(result.swapped)
        assertEquals(mapOf("AUTOMAP" to "DPAD_UP"), result.changes)
    }

    @Test
    fun clearingLeavesNoButton() {
        val changes = ButtonMap.clear(Engine.UZDOOM, true, emptyMap(), PadAction.JUMP)
        assertEquals(mapOf("JUMP" to ""), changes)
        assertNull(ButtonMap.effective(Engine.UZDOOM, true, changes)[PadAction.JUMP])
    }

    @Test
    fun puttingTheDefaultBackForgetsTheChange() {
        val moved = ButtonMap.assign(Engine.UZDOOM, true, emptyMap(), PadAction.AUTOMAP, PadButton.DPAD_UP).changes
        val back = ButtonMap.assign(Engine.UZDOOM, true, moved, PadAction.AUTOMAP, PadButton.Y).changes
        assertTrue(back.isEmpty())
    }

    @Test
    fun changesFromAnotherEngineAreIgnored() {
        val layout = ButtonMap.effective(Engine.CHOCOLATE_DOOM, true, mapOf("JUMP" to "A", "NOT_A_THING" to "B"))
        assertFalse(PadAction.JUMP in layout)
        assertEquals(ButtonMap.defaults(Engine.CHOCOLATE_DOOM), layout.filterValues { it != null })
    }

    @Test
    fun uzdoomGetsEveryButtonWithUnmappedOnesEmpty() {
        val lines = ButtonMap.uzdoomBindings(ButtonMap.effective(Engine.UZDOOM, true, emptyMap()))
        assertEquals("+attack", lines["RTrigger"])
        assertEquals("+use", lines["Pad_A"])
        assertEquals("+crouch", lines["Pad_B"])
        assertEquals("", lines["DPadUp"])
        assertEquals("toggle cl_run", lines["LThumb"])
        assertEquals("menu_main", lines["Pad_Start"])
    }

    @Test
    fun razeBindsAndUnbinds() {
        val commands = ButtonMap.razeCommands(ButtonMap.effective(Engine.RAZE, true, emptyMap()), KnownGame.DUKE3D)
        assertTrue("bind rtrigger +Fire" in commands)
        assertTrue("bind ltrigger +Quick_Kick" in commands)
        assertTrue("bind pad_a +Open" in commands)
        assertTrue("bind dpaddown turnaround" in commands)
        assertTrue("unbind lthumb" in commands)   // always run: the left click does nothing
        val blood = ButtonMap.razeCommands(ButtonMap.effective(Engine.RAZE, true, emptyMap()), KnownGame.BLOOD)
        assertTrue("bind ltrigger +Alt_Fire" in blood)
    }

    @Test
    fun chocolateDoomMapsVirtualButtonsToRealOnes() {
        val (main, extra) = ButtonMap.chocolateSettings(ButtonMap.effective(Engine.CHOCOLATE_DOOM, true, emptyMap()))
        assertEquals("0", main["joyb_fire"])
        assertEquals("22", extra["joystick_physical_button0"])  // fire = RT
        assertEquals("0", extra["joystick_physical_button1"])   // use = A
        assertEquals("6", extra["joystick_physical_button3"])   // Start: the game's menu
        val cleared = ButtonMap.effective(Engine.CHOCOLATE_DOOM, true, mapOf("AUTOMAP" to ""))
        assertEquals("-1", ButtonMap.chocolateSettings(cleared).second["joyb_toggle_automap"])
    }

    /** Crispy Doom reads Chocolate Doom's settings plus joyb_jump, which Chocolate Doom must not get. */
    @Test
    fun onlyCrispyDoomGetsAJumpButton() {
        val crispy = ButtonMap.chocolateSettings(ButtonMap.effective(Engine.CRISPY_DOOM, true, emptyMap())).second
        assertEquals("7", crispy["joyb_jump"])
        assertEquals("2", crispy["joystick_physical_button7"])  // jump = X
        val chocolate = ButtonMap.chocolateSettings(ButtonMap.effective(Engine.CHOCOLATE_DOOM, true, emptyMap())).second
        assertFalse("joyb_jump" in chocolate)
        assertTrue(ButtonMap.note(Engine.CRISPY_DOOM, PadAction.JUMP) != null)
        assertNull(ButtonMap.note(Engine.UZDOOM, PadAction.JUMP))
    }

    @Test
    fun aLayoutSurvivesTheTripToTheGameScreen() {
        val layout = ButtonMap.effective(Engine.RAZE, false, mapOf("JUMP" to ""))
        assertEquals(layout, ButtonMap.decode(ButtonMap.encode(layout)))
    }

    @Test
    fun theControlsPanelFollowsTheLayout() {
        val changed = ButtonMap.effective(Engine.UZDOOM, true, ButtonMap.assign(Engine.UZDOOM, true, emptyMap(), PadAction.JUMP, PadButton.Y).changes)
        val help = Controls.help(Engine.UZDOOM, null, changed)
        assertTrue(help.contains("Y" to "Jump"))
        assertTrue(help.contains("X" to "Automap"))
        assertTrue(help.contains("LB / RB" to "Weapons"))
        assertEquals("Jump", Controls.touchLabels(Engine.UZDOOM, null, changed)["Y"])
    }
}
