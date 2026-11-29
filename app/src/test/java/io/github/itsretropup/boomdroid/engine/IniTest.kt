package io.github.itsretropup.boomdroid.engine

import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks that our .ini edits change only what they should (see Ini.merge). */
class IniTest {

    private val ours = linkedMapOf("gl_es" to "true", "vid_preferbackend" to "2")

    @Test fun emptyFileGetsTheSection() = assertEquals(
        "[GlobalSettings]\ngl_es=true\nvid_preferbackend=2\n",
        Ini.merge("", "GlobalSettings", ours),
    )

    @Test fun existingValuesAreReplacedAndOthersKept() = assertEquals(
        "# UZDoom's notes\n[GlobalSettings]\nfullscreen_hack=1\ngl_es=true\nvid_preferbackend=2\n\n[Doom.Bindings]\npad_a=+use\n",
        Ini.merge(
            "# UZDoom's notes\n[GlobalSettings]\nfullscreen_hack=1\ngl_es=false\n\n[Doom.Bindings]\npad_a=+use\n",
            "GlobalSettings", ours,
        ),
    )

    /** A same-named setting in another section must not be touched. */
    @Test fun otherSectionsAreLeftAlone() = assertEquals(
        "[Doom.ConsoleVariables]\ngl_es=false\n\n[GlobalSettings]\ngl_es=true\nvid_preferbackend=2\n",
        Ini.merge("[Doom.ConsoleVariables]\ngl_es=false\n", "GlobalSettings", ours),
    )

    @Test fun mergingTwiceChangesNothing() {
        val once = Ini.merge("[GlobalSettings]\nvolume=0.5\n", "GlobalSettings", ours)
        assertEquals(once, Ini.merge(once, "GlobalSettings", ours))
    }

    /** UZDoom's key names are the same whatever the case: pad_a and Pad_A are one setting. */
    @Test fun namesMatchWhateverTheCase() = assertEquals(
        "[Doom.Bindings]\nPad_A=+attack\nPad_Start=menu_main\n",
        Ini.merge("[Doom.Bindings]\npad_a=+use\nPad_Start=menu_main\n", "Doom.Bindings", linkedMapOf("Pad_A" to "+attack", "Pad_Start" to "menu_main")),
    )

    /** Raze's folder lists repeat "Path=": the whole section is swapped, the rest is kept. */
    @Test fun replaceSectionSwapsOnlyThatSection() = assertEquals(
        "[GlobalSettings]\ngl_es=true\n\n[GameSearch.Directories]\nPath=/new/Blood\nPath=/new/Duke\n\n[Other]\nx=1\n",
        Ini.replaceSection(
            "[GlobalSettings]\ngl_es=true\n\n[GameSearch.Directories]\nPath=/old\n\n[Other]\nx=1\n",
            "GameSearch.Directories", listOf("Path=/new/Blood", "Path=/new/Duke"),
        ),
    )

    @Test fun replaceSectionAddsAMissingSection() = assertEquals(
        "[A]\nx=1\n\n[GameSearch.Directories]\nPath=/g\n",
        Ini.replaceSection("[A]\nx=1\n", "GameSearch.Directories", listOf("Path=/g")),
    )
}
