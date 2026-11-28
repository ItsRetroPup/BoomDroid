package io.github.itsretropup.boomdroid.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests run on the computer (./gradlew testDebugUnitTest), with no handheld needed.
 * Each @Test checks one small rule, so if it ever breaks, the test's name says what broke.
 */
class TabTest {
    @Test
    fun rbMovesRightAndStopsAtTheLastTab() {
        assertEquals(Tab.Games, Tab.Home.next())
        assertEquals(Tab.Games, Tab.Games.next())
    }

    @Test
    fun lbMovesLeftAndStopsAtTheFirstTab() {
        assertEquals(Tab.Home, Tab.Games.previous())
        assertEquals(Tab.Home, Tab.Home.previous())
    }
}
