package io.github.itsretropup.boomdroid.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pins and saved names (see UiSettings). */
class UiSettingsTest {

    @Test fun pinAddsAtTheEnd() =
        assertEquals(listOf(4L, 9L), UiSettings(pins = listOf(4)).togglePin(9).pins)

    @Test fun pinTwiceUnpins() {
        val settings = UiSettings().togglePin(7).togglePin(7)
        assertFalse(settings.isPinned(7))
        assertTrue(settings.pins.isEmpty())
    }

    @Test fun pinsSurviveSaving() {
        val pins = listOf(12L, 5L, 9L)
        assertEquals(pins, UiSettings.pinsFromText(UiSettings.pinsToText(pins)))
    }

    @Test fun damagedPinTextIsSkipped() =
        assertEquals(listOf(3L, 8L), UiSettings.pinsFromText("3,,x, 8,3"))

    @Test fun noPinsSaved() = assertTrue(UiSettings.pinsFromText(null).isEmpty())

    @Test fun knownEnumName() =
        assertEquals(LibraryView.GRID, UiSettings.enumOrDefault("GRID", LibraryView.LIST))

    @Test fun unknownEnumNameFallsBack() =
        assertEquals(AccentChoice.GAME, UiSettings.enumOrDefault("MAUVE", AccentChoice.GAME))
}
