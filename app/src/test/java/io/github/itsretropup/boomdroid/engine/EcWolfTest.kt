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

    /** A skill skips the title screen: a new game on MAP01. Without one, nothing is added. */
    @Test fun skillStartsTheFirstLevel() {
        val args = EcWolf.arguments("/c", "wl6", "/s", 1920, 1080, skill = 3)
        assertEquals(listOf("--skill", "3", "--tedlevel", "MAP01"), args.takeLast(4))
        assertEquals(false, "--skill" in EcWolf.arguments("/c", "wl6", "/s", 1920, 1080))
    }

    /** The approved layout: RT fires (43), B opens doors (1), LT runs (41), Y map, LB/RB weapons. */
    @Test fun newSettingsFile() = assertEquals(
        "BaseDataPaths = \"/b/iwads/Wolfenstein 3D\";\nShowIWadPicker = 0;\nAlwaysRun = 1;\nViewSize = 20;\n" +
            "Joystick_Attack = 43;\nJoystick_Use = 1;\nJoystick_Run = 41;\nJoystick_Automap = 3;\n" +
            "Joystick_Prev_Weapon = 9;\nJoystick_Next_Weapon = 10;\nJoystick_Strafe = -1;\n" +
            "Keyboard_Automap = 9;\nKeyboard_Show_Status = -1;\n",
        EcWolf.settings("", File("/b/iwads/Wolfenstein 3D")),
    )

    /** A changed button reaches ECWolf; an action with no button gets -1. */
    @Test fun changedButtons() {
        val layout = ButtonMap.defaults(Engine.ECWOLF) + mapOf(
            ButtonMap.PadAction.FIRE to ButtonMap.PadButton.A,
            ButtonMap.PadAction.AUTOMAP to null,
        )
        val settings = EcWolf.buttonSettings(layout)
        assertEquals("0", settings["Joystick_Attack"])
        assertEquals("-1", settings["Joystick_Automap"])
    }

    /** ECWolf's own settings stay; ours replace their old lines, whatever the capitals (in our spelling). */
    @Test fun existingSettingsAreKept() = assertEquals(
        "Vsync = 1;\nBaseDataPaths = \"/new\";\nShowIWadPicker = 0;\n",
        EcWolf.setValues(
            "Vsync = 1;\nbasedatapaths = \"/old\";\n",
            linkedMapOf("BaseDataPaths" to "\"/new\"", "ShowIWadPicker" to "0"),
        ),
    )

    @Test fun quotesInFolderNamesAreEscaped() = assertEquals(
        "BaseDataPaths = \"/b/Wolf \\\"3D\\\"\";",
        EcWolf.settings("", File("/b/Wolf \"3D\"")).lines().first(),
    )
}
