package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.FileKind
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
}
