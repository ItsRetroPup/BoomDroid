package io.github.itsretropup.boomdroid.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Checks ECWolf's command line and settings file edits (see EcWolf). */
class EcWolfTest {

    @Test fun commandLine() = assertEquals(
        listOf(
            "ecwolf", "--config", "/b/configs/ecwolf/ecwolf.cfg", "--data", "wl6",
            "--savedir", "/b/saves/ecwolf/p1", "--fullscreen", "--res", "1920", "1080",
            "--file", "/b/mods/wolf3d/a.pk3", "--file", "/b/mods/wolf3d/b.pk3", "--nowait",
        ),
        EcWolf.arguments(
            "/b/configs/ecwolf/ecwolf.cfg", "wl6", "/b/saves/ecwolf/p1", 1920, 1080,
            mods = listOf("/b/mods/wolf3d/a.pk3", "/b/mods/wolf3d/b.pk3"), extra = listOf("--nowait"),
        ),
    )

    @Test fun newSettingsFile() = assertEquals(
        "BaseDataPaths = \"/b/iwads/Wolfenstein 3D\";\nShowIWadPicker = 0;\n",
        EcWolf.settings("", File("/b/iwads/Wolfenstein 3D")),
    )

    /** ECWolf's own settings stay; ours replace their old lines, whatever the capitals (in our spelling). */
    @Test fun existingSettingsAreKept() = assertEquals(
        "Vsync = 1;\nBaseDataPaths = \"/new\";\nShowIWadPicker = 0;\n",
        EcWolf.setValues(
            "Vsync = 1;\nbasedatapaths = \"/old\";\n",
            linkedMapOf("BaseDataPaths" to "\"/new\"", "ShowIWadPicker" to "0"),
        ),
    )

    @Test fun quotesInFolderNamesAreEscaped() = assertEquals(
        "BaseDataPaths = \"/b/Wolf \\\"3D\\\"\";\nShowIWadPicker = 0;\n",
        EcWolf.settings("", File("/b/Wolf \"3D\"")),
    )
}
