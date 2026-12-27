package io.github.itsretropup.boomdroid.engine

import android.view.KeyEvent
import io.github.itsretropup.boomdroid.engine.DashboardButtons.Action
import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks the second-screen dashboard's buttons (see the top of DashboardButtons.kt). */
class DashboardButtonsTest {

    @Test
    fun doomEnginesGetSevenWeaponSlots() {
        for (engine in listOf(Engine.UZDOOM, Engine.CHOCOLATE_DOOM, Engine.CRISPY_DOOM)) {
            val weapons = DashboardButtons.weapons(engine)
            assertEquals(listOf("1", "2", "3", "4", "5", "6", "7"), weapons.map { it.label })
            assertEquals(Action.Key(KeyEvent.KEYCODE_1), weapons.first().action)
            assertEquals(Action.Key(KeyEvent.KEYCODE_7), weapons.last().action)
        }
    }

    @Test
    fun buildGamesAlsoGetEightNineAndZero() {
        val weapons = DashboardButtons.weapons(Engine.RAZE)
        assertEquals("1234567890", weapons.joinToString("") { it.label })
        assertEquals(Action.Key(KeyEvent.KEYCODE_0), weapons.last().action)
    }

    @Test
    fun actionsSendTheKeysThePauseMenuUses() {
        val actions = DashboardButtons.actions(Engine.UZDOOM).associate { it.label to it.action }
        assertEquals(Action.Key(KeyEvent.KEYCODE_F6), actions["Quick save"])
        assertEquals(Action.Key(KeyEvent.KEYCODE_F3), actions["Load"])
        assertEquals(Action.Key(KeyEvent.KEYCODE_TAB), actions["Map"])
        assertEquals(Action.Key(KeyEvent.KEYCODE_ESCAPE), actions["Game menu"])
        assertEquals(Action.Console, actions["Console"])
    }

    /** Wolfenstein 3D's quick save is F8 (its F6 opens the controls menu). */
    @Test
    fun ecwolfQuickSavesWithF8() {
        val actions = DashboardButtons.actions(Engine.ECWOLF).associate { it.label to it.action }
        assertEquals(Action.Key(KeyEvent.KEYCODE_F8), actions["Quick save"])
    }

    @Test
    fun everyEngineSaysConsole() {
        for (engine in Engine.entries) {
            val labels = DashboardButtons.actions(engine).map { it.label }
            assertEquals(listOf("Quick save", "Load", "Map", "Console", "Game menu"), labels)
        }
    }
}
