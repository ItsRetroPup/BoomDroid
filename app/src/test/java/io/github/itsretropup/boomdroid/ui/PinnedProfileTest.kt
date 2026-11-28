package io.github.itsretropup.boomdroid.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class PinnedProfileTest {
    private fun pin(mods: Int) = PinnedProfile("Test", "Doom II", "UZDoom", mods, "never", Color.Black, Color.Black)

    @Test
    fun detailsLeaveOutModsWhenThereAreNone() = assertEquals("UZDoom", pin(0).details)

    @Test
    fun detailsUseSingularForOneMod() = assertEquals("UZDoom · 1 mod", pin(1).details)

    @Test
    fun detailsCountSeveralMods() = assertEquals("UZDoom · 2 mods", pin(2).details)
}
