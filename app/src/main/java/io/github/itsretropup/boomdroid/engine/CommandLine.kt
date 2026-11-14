package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.FileKind

/** One mod to load: where it is and what kind of file it is. */
data class ModFile(val path: String, val kind: FileKind)

/**
 * Builds Chocolate Doom's command line. Plain Kotlin with no Android code, so the unit tests
 * can check the exact list (see CommandLineTest).
 *
 * How Chocolate Doom loads mods:
 *  -file a.wad b.wad   PWADs, in exactly this order. When two files contain a lump with the
 *                      same name, the later file wins, so this order is the load order.
 *  -dehlump            also apply DEHACKED patches stored *inside* those WADs. Many mods keep
 *                      their weapon and monster changes there instead of in a separate .deh.
 *  -deh x.deh y.deh    separate DeHackEd patch files, in this order.
 *
 * One limit to know about: Chocolate Doom always applies the .deh files before the WADs'
 * built-in patches, whatever order they appear in the profile. Load order is exact *within*
 * the WADs and within the .deh files. That's rarely a problem in practice.
 */
object CommandLine {

    fun chocolateDoom(
        iwad: String,
        mods: List<ModFile>,
        mainConfig: String,
        extraConfig: String,
        saveDir: String,
    ): List<String> {
        val wads = mods.filter { it.kind == FileKind.PWAD }.map { it.path }
        val patches = mods.filter { it.kind == FileKind.DEH }.map { it.path }
        // buildList: start with an empty list, add() to it, and get a read-only List at the end.
        return buildList {
            add("-iwad"); add(iwad)
            if (wads.isNotEmpty()) {
                add("-file"); addAll(wads)
                add("-dehlump")
            }
            if (patches.isNotEmpty()) {
                add("-deh"); addAll(patches)
            }
            add("-config"); add(mainConfig)
            add("-extraconfig"); add(extraConfig)
            add("-savedir"); add(saveDir)
        }
    }

    /** Which kinds of mod Chocolate Doom can load. PK3s need UZDoom (milestone 6). */
    val CHOCOLATE_DOOM_MODS = setOf(FileKind.PWAD, FileKind.DEH)
}
