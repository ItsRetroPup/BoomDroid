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

    // --- replaceSection: whole lists of Path= lines (Raze's search folders) ---

    @Test fun replaceAddsAMissingSection() = assertEquals(
        "[GlobalSettings]\ngl_es=true\n\n[GameSearch.Directories]\nPath=/a\nPath=/b\n",
        Ini.replaceSection("[GlobalSettings]\ngl_es=true\n", "GameSearch.Directories", listOf("Path=/a", "Path=/b")),
    )

    @Test fun replaceSwapsTheWholeSectionAndKeepsTheRest() = assertEquals(
        "[GameSearch.Directories]\nPath=/new\n\n[GlobalSettings]\ngl_es=true\n",
        Ini.replaceSection(
            "[GameSearch.Directories]\nPath=/old1\nPath=/old2\n\n[GlobalSettings]\ngl_es=true\n",
            "GameSearch.Directories", listOf("Path=/new"),
        ),
    )

    @Test fun replaceTheLastSection() = assertEquals(
        "[A]\nx=1\n\n[B]\nPath=/z\n",
        Ini.replaceSection("[A]\nx=1\n\n[B]\nPath=/y\n", "B", listOf("Path=/z")),
    )
}
