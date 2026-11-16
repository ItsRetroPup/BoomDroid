package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.library.KnownGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TouchLabelsTest {
    @Test
    fun bloodShowsItsOwnLayout() {
        val labels = TouchLabels.labelsFor(Engine.RAZE, KnownGame.BLOOD)
        assertEquals("Jump", labels["LT"])
        assertEquals("Alt fire", labels["RB"])
        assertEquals("Run", labels["X"])
        assertEquals("Fire", labels["RT"])
    }

    @Test
    fun otherBuildGamesUseTheCommonLayout() {
        val labels = TouchLabels.labelsFor(Engine.RAZE, KnownGame.DUKE3D)
        assertEquals("Run", labels["LT"])
        assertEquals("Next", labels["RB"])
        assertEquals("Jump", labels["X"])
    }

    @Test
    fun chocolateDoomHasNoJumpOrSelect() {
        val labels = TouchLabels.labelsFor(Engine.CHOCOLATE_DOOM, KnownGame.DOOM2)
        assertNull(labels["X"])
        assertNull(labels["Select"])
        assertEquals("Fire", labels["A"])
    }
}
