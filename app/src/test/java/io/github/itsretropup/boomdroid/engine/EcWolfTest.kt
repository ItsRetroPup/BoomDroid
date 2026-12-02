package io.github.itsretropup.boomdroid.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Checks ECWolf's command line, settings file edits and game detection (see EcWolf). */
class EcWolfTest {

    @get:Rule val temp = TemporaryFolder()

    @Test fun commandLine() = assertEquals(
        listOf(
            "ecwolf", "--config", "/b/configs/ecwolf/ecwolf.cfg", "--data", "wl6",
            "--savedir", "/b/saves/ecwolf/p1", "--fullscreen", "--res", "1920", "1080", "--nowait",
        ),
        EcWolf.arguments("/b/configs/ecwolf/ecwolf.cfg", "wl6", "/b/saves/ecwolf/p1", 1920, 1080, listOf("--nowait")),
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

    @Test fun findsTheGameByFileEnding() {
        val folder = temp.newFolder("Wolf3D")
        File(folder, "VSWAP.WL6").writeText("")
        File(folder, "GAMEMAPS.WL6").writeText("")
        File(folder, "readme.txt").writeText("")
        assertEquals("wl6", EcWolf.dataExtension(folder))
    }

    /** A folder with both the full game and the shareware picks the full game. */
    @Test fun fullGameBeatsShareware() {
        val folder = temp.newFolder("Both")
        File(folder, "VSWAP.WL1").writeText("")
        File(folder, "VSWAP.WL6").writeText("")
        assertEquals("wl6", EcWolf.dataExtension(folder))
    }

    @Test fun noGameInFolder() = assertNull(EcWolf.dataExtension(temp.newFolder("Empty")))
}
