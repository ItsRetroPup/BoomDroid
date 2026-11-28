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
}
