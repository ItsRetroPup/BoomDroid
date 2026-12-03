package io.github.itsretropup.boomdroid.library

import io.github.itsretropup.boomdroid.library.GameFolders.Entry
import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks which part of a picked folder is "the game", using the real layout of your Steam and GOG folders. */
class GameFoldersTest {

    private fun entries(vararg paths: String) = paths.map { Entry(it, 100) }

    /** Your Steam Shadow Warrior: the game in gameroot/, the store's launcher in bin/. */
    @Test fun steamKeepsTheGameInGameroot() {
        val plans = GameFolders.plan(
            entries(
                "bin/launcher.exe", "bin/steam_api.dll",
                "gameroot/SW.GRP", "gameroot/classic/Sw.grp", "gameroot/classic/WT.GRP", "gameroot/addons/TD.grp", "gameroot/addons/WT.GRP",
            ),
            pickedName = "Shadow Warrior Classic",
        )
        assertEquals(1, plans.size)
        assertEquals("Shadow Warrior Classic", plans[0].destName)   // "gameroot" says nothing, so the picked folder's name
        assertEquals("gameroot/", plans[0].prefix)
        assertEquals(5, plans[0].files.size)                        // not bin/
    }

    @Test fun aFolderThatIsTheGameIsCopiedWhole() {
        val plans = GameFolders.plan(entries("DUKE3D.GRP", "dukedc.grp", "music/track01.ogg"), "Duke3d")
        assertEquals(listOf("Duke3d"), plans.map { it.destName })
        assertEquals("", plans[0].prefix)
        assertEquals(3, plans[0].files.size)
    }

    @Test fun aFolderOfSeveralGamesGivesOneCopyEach() {
        val plans = GameFolders.plan(
            entries("Blood/BLOOD.RFF", "Blood/SOUNDS.RFF", "Duke Nukem 3D/DUKE3D.GRP", "Duke Nukem 3D/dukedc.grp", "Other/readme.txt"),
            "common",
        )
        assertEquals(listOf("Blood", "Duke Nukem 3D"), plans.map { it.destName }.sorted())
    }

    @Test fun anAddOnOnlyFolderStillCountsWhenNoMainGameIsThere() {
        val plans = GameFolders.plan(entries("dukedc.grp", "readme.txt"), "Duke addon")
        assertEquals(1, plans.size)
    }

    @Test fun aFolderWithNoGameGivesNothing() {
        assertEquals(emptyList<GameFolders.Plan>(), GameFolders.plan(entries("photos/a.jpg", "doom2.wad"), "Pics"))
    }

    @Test fun namesAreSafeFolderNames() {
        assertEquals("Duke Nukem 3D", GameFolders.destinationName("", "Duke Nukem 3D"))
        assertEquals("Blood", GameFolders.destinationName("x/Blood", "common"))
        assertEquals("Shadow Warrior", GameFolders.destinationName("Shadow Warrior/gameroot", "common"))
        assertEquals("Game", GameFolders.destinationName("", "..."))
    }

    /** Steam's Wolfenstein 3D: the game in base/, DOSBox and its settings beside it. */
    @Test fun steamWolfensteinKeepsBase() {
        val plans = GameFolders.plan(
            entries(
                "dosbox/DOSBox.exe", "dosbox.conf",
                "base/VSWAP.WL6", "base/GAMEMAPS.WL6", "base/MAPHEAD.WL6", "base/AUDIOT.WL6", "base/WOLF3D.EXE",
            ),
            pickedName = "Wolfenstein 3D",
        )
        assertEquals(listOf("Wolfenstein 3D"), plans.map { it.destName })   // "base" says nothing
        assertEquals("base/", plans[0].prefix)
        assertEquals(5, plans[0].files.size)
    }
}
