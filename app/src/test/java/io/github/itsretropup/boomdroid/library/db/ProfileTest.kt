package io.github.itsretropup.boomdroid.library.db

import io.github.itsretropup.boomdroid.library.KnownGame
import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks the load-order editing and naming rules of [Profile], and its [Converters]. */
class ProfileTest {

    private fun profile(vararg mods: Long, name: String = "Profile 1") =
        Profile(id = 1, name = name, game = KnownGame.DOOM2, modIds = mods.toList(), createdAt = 0)

    @Test fun moveUp() = assertEquals(listOf(2L, 1L, 3L), profile(1, 2, 3).moved(1, -1).modIds)

    @Test fun moveDown() = assertEquals(listOf(2L, 1L, 3L), profile(1, 2, 3).moved(0, +1).modIds)

    @Test fun movingTheFirstUpDoesNothing() =
        assertEquals(listOf(1L, 2L), profile(1, 2).moved(0, -1).modIds)

    @Test fun movingTheLastDownDoesNothing() =
        assertEquals(listOf(1L, 2L), profile(1, 2).moved(1, +1).modIds)

    @Test fun addedModsGoLast() = assertEquals(listOf(1L, 2L, 9L), profile(1, 2).withMod(9).modIds)

    @Test fun addingTwiceKeepsOneCopy() = assertEquals(listOf(1L, 2L), profile(1, 2).withMod(2).modIds)

    @Test fun remove() = assertEquals(listOf(1L, 3L), profile(1, 2, 3).withoutMod(2).modIds)

    @Test fun firstNameIsProfile1() = assertEquals("Profile 1", Profile.nextName(emptyList()))

    @Test fun nextNameSkipsTakenNumbers() = assertEquals(
        "Profile 2",
        Profile.nextName(listOf(profile(name = "Profile 1"), profile(name = "Profile 3"))),
    )

    @Test fun copyNames() {
        assertEquals("Maps (copy)", Profile.copyName("Maps", listOf(profile(name = "Maps"))))
        assertEquals(
            "Maps (copy 2)",
            Profile.copyName("Maps", listOf(profile(name = "Maps"), profile(name = "Maps (copy)"))),
        )
    }

    @Test fun convertersRoundTrip() {
        val converters = Converters()
        assertEquals("7,3", converters.idsToText(listOf(7, 3)))
        assertEquals(listOf(7L, 3L), converters.textToIds("7,3"))
        assertEquals(emptyList<Long>(), converters.textToIds(""))
        assertEquals(listOf(7L), converters.textToIds("7,oops"))
    }
}
