package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.library.FileKind
import io.github.itsretropup.boomdroid.library.KnownGame

/** One mod to load: where it is and what kind of file it is. */
data class ModFile(val path: String, val kind: FileKind)

/**
 * Builds each engine's command line. Plain Kotlin with no Android code, so the unit tests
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

    /**
     * UZDoom's command line. Almost the same idea as Chocolate Doom's:
     *  -file      WADs *and* PK3s, in load order (UZDoom reads both). It also applies any
     *             DEHACKED patch inside them by itself, so there's no -dehlump.
     *  -deh       separate DeHackEd patches, in load order.
     *  -config    its settings file (an .ini).
     *  -savedir   where saved games go.
     *  -exec      a file of console commands to run once at start. We use it to set up the
     *             controller the first time (see [UzDoom.controlsFile]); null means skip it.
     */
    fun uzdoom(
        iwad: String,
        mods: List<ModFile>,
        config: String,
        saveDir: String,
        exec: String?,
    ): List<String> {
        val files = mods.filter { it.kind == FileKind.PWAD || it.kind == FileKind.PK3 }.map { it.path }
        val patches = mods.filter { it.kind == FileKind.DEH }.map { it.path }
        return buildList {
            add("-iwad"); add(iwad)
            if (files.isNotEmpty()) {
                add("-file"); addAll(files)
            }
            if (patches.isNotEmpty()) {
                add("-deh"); addAll(patches)
            }
            add("-config"); add(config)
            add("-savedir"); add(saveDir)
            if (exec != null) {
                add("-exec"); add(exec)
            }
        }
    }

    /**
     * The engines that can play a game with these mods, best first ("Automatic" picks the first).
     *  - Heretic and Hexen: only UZDoom (Chocolate Doom in BoomDroid only plays Doom).
     *  - A Doom game with a PK3 mod: only UZDoom, because Chocolate Doom can't read PK3s.
     *  - Any other Doom game: Chocolate Doom first, for the original look and feel, or UZDoom.
     */
    fun compatibleEngines(game: KnownGame, modKinds: Collection<FileKind>): List<Engine> =
        if (game.engine == Engine.UZDOOM || FileKind.PK3 in modKinds) listOf(Engine.UZDOOM)
        else listOf(Engine.CHOCOLATE_DOOM, Engine.UZDOOM)

    /**
     * Which engine runs a game with these mods: the player's [chosen] engine if it can, or
     * otherwise the best one. If you chose Chocolate Doom and later add a PK3 mod, the profile
     * plays in UZDoom until the PK3 is removed again, then it's back to your choice.
     */
    fun engineFor(game: KnownGame, modKinds: Collection<FileKind>, chosen: Engine? = null): Engine {
        val engines = compatibleEngines(game, modKinds)
        return if (chosen != null && chosen in engines) chosen else engines.first()
    }
}
