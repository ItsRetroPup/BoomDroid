package io.github.itsretropup.boomdroid.engine

/**
 * Builds each engine's command line: the words the C `main(argc, argv)` receives, exactly as
 * if you'd typed them in a terminal on a PC.
 *
 * Plain Kotlin with no Android code, so the unit tests can check the exact list on your
 * computer (see CommandLineTest). Mods (-file, -deh) join in milestone 5.
 */
object CommandLine {

    /**
     * Chocolate Doom's options:
     *  -iwad         which game data file to play (freedoom1.wad, doom2.wad...)
     *  -config       its main settings file (the settings the original 1993 Doom had)
     *  -extraconfig  its extended settings file (Chocolate Doom's own additions)
     *  -savedir      where to keep saved games
     */
    fun chocolateDoom(iwad: String, mainConfig: String, extraConfig: String, saveDir: String): List<String> =
        listOf(
            "-iwad", iwad,
            "-config", mainConfig,
            "-extraconfig", extraConfig,
            "-savedir", saveDir,
        )

    /**
     * UZDoom's options. Almost the same as Chocolate Doom's:
     *  -config    its settings file (an .ini)
     *  -exec      a file of console commands to run once at start. We use it to set up the
     *             controller the first time (see UzDoom.controlsFile); null means skip it.
     *  +set       sets a console variable for this run. quicksaverotation 1 makes Quick save
     *             write to its own rotating slots straight away, with no "pick a slot" or
     *             "overwrite?" question, so the in-game menu's Quick save is one press.
     */
    fun uzdoom(iwad: String, config: String, saveDir: String, exec: String?): List<String> = buildList {
        // buildList: start with an empty list, add() to it, get a read-only List at the end.
        add("-iwad"); add(iwad)
        add("-config"); add(config)
        add("-savedir"); add(saveDir)
        if (exec != null) {
            add("-exec"); add(exec)
        }
        add("+set"); add("quicksaverotation"); add("1")
    }
}
