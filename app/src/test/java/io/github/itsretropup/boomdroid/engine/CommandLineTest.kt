package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.library.FileKind
import io.github.itsretropup.boomdroid.library.KnownGame
import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks the exact arguments Chocolate Doom gets, especially the order of the mods. */
class CommandLineTest {

    private fun build(vararg mods: ModFile) = CommandLine.chocolateDoom(
        iwad = "/g/doom2.wad",
        mods = mods.toList(),
        mainConfig = "/c/default.cfg",
        extraConfig = "/c/chocolate-doom.cfg",
        saveDir = "/s/profile-1",
    )

    private val settings = listOf(
        "-config", "/c/default.cfg", "-extraconfig", "/c/chocolate-doom.cfg", "-savedir", "/s/profile-1",
    )

    @Test fun noMods() = assertEquals(listOf("-iwad", "/g/doom2.wad") + settings, build())

    /** The milestone's goal: a two-mod profile launches with the right order. */
    @Test fun twoWadsKeepTheirOrder() = assertEquals(
        listOf("-iwad", "/g/doom2.wad", "-file", "/m/maps.wad", "/m/music.wad", "-dehlump") + settings,
        build(ModFile("/m/maps.wad", FileKind.PWAD), ModFile("/m/music.wad", FileKind.PWAD)),
    )

    @Test fun reversedOrderIsReversed() = assertEquals(
        listOf("-iwad", "/g/doom2.wad", "-file", "/m/music.wad", "/m/maps.wad", "-dehlump") + settings,
        build(ModFile("/m/music.wad", FileKind.PWAD), ModFile("/m/maps.wad", FileKind.PWAD)),
    )

    @Test fun dehPatchesKeepTheirOrder() = assertEquals(
        listOf("-iwad", "/g/doom2.wad", "-file", "/m/maps.wad", "-dehlump", "-deh", "/m/a.deh", "/m/b.deh") + settings,
        build(
            ModFile("/m/a.deh", FileKind.DEH),
            ModFile("/m/maps.wad", FileKind.PWAD),
            ModFile("/m/b.deh", FileKind.DEH),
        ),
    )

    @Test fun pk3sAreLeftOut() = assertEquals(
        listOf("-iwad", "/g/doom2.wad") + settings,
        build(ModFile("/m/brutal.pk3", FileKind.PK3)),
    )

    // --- UZDoom ------------------------------------------------------------------------------

    private fun uzdoom(vararg mods: ModFile, exec: String? = null) = CommandLine.uzdoom(
        iwad = "/g/heretic.wad",
        mods = mods.toList(),
        config = "/c/uzdoom.ini",
        saveDir = "/s/profile-2",
        exec = exec,
    )

    private val uzSettings = listOf("-config", "/c/uzdoom.ini", "-savedir", "/s/profile-2")

    @Test fun uzdoomNoMods() = assertEquals(listOf("-iwad", "/g/heretic.wad") + uzSettings, uzdoom())

    /** PK3s and WADs share one -file list, so their order between each other is kept too. */
    @Test fun uzdoomKeepsPk3AndWadOrder() = assertEquals(
        listOf("-iwad", "/g/heretic.wad", "-file", "/m/gameplay.pk3", "/m/maps.wad", "/m/hud.pk3",
            "-deh", "/m/fix.deh") + uzSettings,
        uzdoom(
            ModFile("/m/gameplay.pk3", FileKind.PK3),
            ModFile("/m/maps.wad", FileKind.PWAD),
            ModFile("/m/fix.deh", FileKind.DEH),
            ModFile("/m/hud.pk3", FileKind.PK3),
        ),
    )

    @Test fun uzdoomRunsControlsFileWhenGiven() = assertEquals(
        listOf("-iwad", "/g/heretic.wad") + uzSettings + listOf("-exec", "/c/controls.cfg"),
        uzdoom(exec = "/c/controls.cfg"),
    )

    // --- Which engine ----------------------------------------------------------------------

    @Test fun doomWithWadsUsesChocolateDoom() = assertEquals(
        Engine.CHOCOLATE_DOOM,
        CommandLine.engineFor(KnownGame.DOOM2, listOf(FileKind.PWAD, FileKind.DEH)),
    )

    @Test fun aPk3MovesDoomToUzdoom() = assertEquals(
        Engine.UZDOOM,
        CommandLine.engineFor(KnownGame.DOOM2, listOf(FileKind.PWAD, FileKind.PK3)),
    )

    @Test fun hereticAndHexenAlwaysUseUzdoom() {
        assertEquals(Engine.UZDOOM, CommandLine.engineFor(KnownGame.HERETIC, emptyList()))
        assertEquals(Engine.UZDOOM, CommandLine.engineFor(KnownGame.HEXEN, listOf(FileKind.PWAD)))
    }

    @Test fun doomCanChooseEitherEngine() = assertEquals(
        listOf(Engine.CHOCOLATE_DOOM, Engine.UZDOOM),
        CommandLine.compatibleEngines(KnownGame.DOOM2, listOf(FileKind.PWAD)),
    )

    @Test fun chosenUzdoomIsUsed() = assertEquals(
        Engine.UZDOOM,
        CommandLine.engineFor(KnownGame.DOOM2, listOf(FileKind.PWAD), chosen = Engine.UZDOOM),
    )

    @Test fun chosenChocolateDoomGivesWayToAPk3() = assertEquals(
        Engine.UZDOOM,
        CommandLine.engineFor(KnownGame.DOOM2, listOf(FileKind.PK3), chosen = Engine.CHOCOLATE_DOOM),
    )

    @Test fun hereticCantChooseChocolateDoom() {
        assertEquals(listOf(Engine.UZDOOM), CommandLine.compatibleEngines(KnownGame.HERETIC, emptyList()))
        assertEquals(Engine.UZDOOM, CommandLine.engineFor(KnownGame.HERETIC, emptyList(), chosen = Engine.CHOCOLATE_DOOM))
    }
}

/** Raze's command line: how the game is chosen, and which mods are passed. */
class RazeCommandLineTest {

    private fun build(game: KnownGame, file: String, vararg mods: ModFile) = CommandLine.raze(
        game = game,
        gameFile = file,
        mods = mods.toList(),
        config = "/c/raze.ini",
        saveDir = "/s/blood",
        exec = null,
    )

    private val settings = listOf("-config", "/c/raze.ini", "-savedir", "/s/blood")

    /** The folder and file name only: Raze matches the end of the path it found itself. */
    @Test fun gameIsFolderAndFileName() = assertEquals(
        listOf("-iwad", "Blood/BLOOD.RFF") + settings,
        build(KnownGame.BLOOD, "/storage/emulated/0/BoomDroid/iwads/Blood/BLOOD.RFF"),
    )

    @Test fun crypticPassageUsesItsSwitch() = assertEquals(
        listOf("-cryptic") + settings,
        build(KnownGame.BLOOD_CRYPTIC, "/d/iwads/Blood/CRYPTIC.INI"),
    )

    @Test fun onlyBuildModsArePassedInOrder() = assertEquals(
        listOf("-iwad", "Duke/DUKE3D.GRP", "-file", "/m/b.zip", "/m/a.grp") + settings,
        build(
            KnownGame.DUKE3D, "/d/iwads/Duke/DUKE3D.GRP",
            ModFile("/m/b.zip", FileKind.PK3),
            ModFile("/m/doom.wad", FileKind.PWAD),
            ModFile("/m/a.grp", FileKind.GRP),
        ),
    )

    @Test fun buildGamesOnlyPlayInRaze() {
        assertEquals(listOf(Engine.RAZE), CommandLine.compatibleEngines(KnownGame.SHADOW_WARRIOR, listOf(FileKind.PK3)))
        assertEquals(Engine.RAZE, CommandLine.engineFor(KnownGame.DUKE3D, emptyList(), chosen = Engine.UZDOOM))
    }

    @Test fun modsSuitTheirGame() {
        assertEquals(false, CommandLine.canLoad(KnownGame.DUKE3D, FileKind.PWAD))
        assertEquals(true, CommandLine.canLoad(KnownGame.DUKE3D, FileKind.GRP))
        assertEquals(false, CommandLine.canLoad(KnownGame.DOOM2, FileKind.GRP))
        assertEquals(true, CommandLine.canLoad(KnownGame.DOOM2, FileKind.DEH))
    }
}
