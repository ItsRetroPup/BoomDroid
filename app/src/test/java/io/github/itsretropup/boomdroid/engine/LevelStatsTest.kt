package io.github.itsretropup.boomdroid.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LevelStatsTest {
    @Test fun doomShowsAllFourNumbers() {
        val stats = LevelStats.from(intArrayOf(12, 40, 3, 9, 1, 4, 187), "Entryway")!!
        assertEquals(listOf("12/40", "3/9", "1/4", "3:07"), stats.cells().map { it.value })
        assertEquals("Kills 12/40 · Items 3/9 · Secrets 1/4 · Time 3:07", stats.line().replace('\u00A0', ' '))
        assert(" 3:07" !in stats.line())  // "Time" and "3:07" never split across lines
        assertEquals("Entryway", stats.level)
    }

    @Test fun countsTheGameDoesntKeepAreLeftOut() {
        // Quake: no items. A level with no secrets shows no Secrets either.
        val stats = LevelStats.from(intArrayOf(5, 20, -1, -1, 0, 0, 59), null)!!
        assertEquals(listOf("Kills", "Time"), stats.cells().map { it.label })
    }

    @Test fun wolfensteinCallsItemsTreasure() {
        val stats = LevelStats.from(intArrayOf(1, 2, 3, 4, 0, 1, 0), null)!!
        assertEquals("Treasure", stats.cells("Treasure")[1].label)
    }

    @Test fun timePastAnHourHasHours() {
        assertEquals("1:02:03", LevelStats.time(3723))
        assertEquals("0:00", LevelStats.time(0))
    }

    @Test fun colourCodesAndBlankNamesAreCleaned() {
        assertEquals("Hangar", LevelStats.cleanName("\u001cGHangar"))
        assertEquals("Hangar", LevelStats.cleanName("\u001c[Gold]Hangar"))
        assertNull(LevelStats.cleanName("   "))
        assertNull(LevelStats.from(intArrayOf(1, 2), "x"))
    }
}
