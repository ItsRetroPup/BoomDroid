package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.KnownGame

/**
 * Builds each engine's command line: the words the C `main(argc, argv)` receives, exactly as
 * if you'd typed them in a terminal on a PC.
 *
 * Plain Kotlin with no Android code, so the unit tests can check the exact list on your
 * computer (see CommandLineTest).
 */
object CommandLine {

    /**
     * Chocolate Doom's options (Crispy Doom is built on it and takes the same ones):
     *  -iwad         which game data file to play (freedoom1.wad, doom2.wad...)
     *  -config       its main settings file (the settings the original 1993 Doom had)
     *  -extraconfig  its extended settings file (Chocolate Doom's own additions)
     *  -savedir      where to keep saved games
     */
    fun chocolateDoom(
        iwad: String,
        mainConfig: String,
        extraConfig: String,
        saveDir: String,
        content: List<String> = emptyList(),
    ): List<String> =
        listOf(
            "-iwad", iwad,
            "-config", mainConfig,
            "-extraconfig", extraConfig,
            "-savedir", saveDir,
        ) + content

    /**
     * UZDoom's options. Almost the same as Chocolate Doom's:
     *  -config    its settings file (an .ini)
     *  -exec      a file of console commands to run once at start. We use it to set up the
     *             controller the first time (see UzDoom.controlsFile); null means skip it.
     *  +set       sets a console variable for this run. quicksaverotation 1 makes Quick save
     *             write to its own rotating slots straight away, with no "pick a slot" or
     *             "overwrite?" question, so the in-game menu's Quick save is one press.
     */
    fun uzdoom(iwad: String, config: String, saveDir: String, exec: String?, content: List<String> = emptyList()): List<String> = buildList {
        // buildList: start with an empty list, add() to it, get a read-only List at the end.
        add("-iwad"); add(iwad)
        add("-config"); add(config)
        add("-savedir"); add(saveDir)
        if (exec != null) {
            add("-exec"); add(exec)
        }
        add("+set"); add("quicksaverotation"); add("1")
        addAll(content)
    }

    /**
     * Raze's command line (the Build games). Raze understands the same options as UZDoom for
     * settings and saves, but picks the game differently:
     *  -iwad x    which game to play. Raze finds the game files itself, in the folders listed
     *             in its settings (see [Raze.prepare]), then starts the one whose path ends
     *             with x. We give "folder/FILE" (like "Blood/BLOOD.RFF") rather than the whole
     *             path: Raze compares only the end of the path, and both Redneck Rampage games
     *             are called REDNECK.GRP, so the folder name is what tells them apart.
     *  -cryptic,  the two add-ons that are extra files in their main game's folder have their
     *  -route66   own switch instead (Blood: Cryptic Passage, Redneck Rampage: Route 66).
     *  -config    its settings file (an .ini)
     *  -savedir   where to keep saved games
     *  -exec      a file of console commands run at start: our controller layout
     * and then the profile's own extra words, last, so they can override anything before them.
     */
    fun raze(
        game: KnownGame,
        gameFile: String,
        config: String,
        saveDir: String,
        exec: String?,
        content: List<String> = emptyList(),
        extra: List<String> = emptyList(),
    ): List<String> = buildList {
        when (game) {
            KnownGame.BLOOD_CRYPTIC -> add("-cryptic")
            KnownGame.REDNECK_ROUTE66 -> add("-route66")
            else -> {
                // "/a/b/Blood/BLOOD.RFF" -> "Blood/BLOOD.RFF"
                add("-iwad"); add(gameFile.trimEnd('/').split('/').takeLast(2).joinToString("/"))
            }
        }
        add("-config"); add(config)
        add("-savedir"); add(saveDir)
        if (exec != null) {
            add("-exec"); add(exec)
        }
        addAll(content)
        addAll(extra)
    }

    /**
     * A profile's part of the command line, the same words for both engines:
     *  -file a.wad b.pk3   the mods, in load order (a later one wins where two change the same thing)
     *  -deh x.deh          DeHackEd patches, which load differently from WADs
     *  -skill 4            start a new game straight away on that skill (1 = I'm too young to die,
     *                      5 = Nightmare!), skipping the title screen. 0 means don't add it.
     * and then the profile's own extra words, last, so they can override anything before them.
     */
    fun content(files: List<String>, patches: List<String>, skill: Int, extra: String): List<String> = buildList {
        if (files.isNotEmpty()) { add("-file"); addAll(files) }
        if (patches.isNotEmpty()) { add("-deh"); addAll(patches) }
        if (skill in 1..5) { add("-skill"); add(skill.toString()) }
        addAll(split(extra))
    }

    /**
     * Splits typed text into words the way a terminal does: spaces separate words, and
     * "double quotes" keep spaces inside one word. `-warp 7 +name "Doom Guy"` gives
     * [-warp, 7, +name, Doom Guy].
     */
    fun split(text: String): List<String> {
        val words = mutableListOf<String>()
        val word = StringBuilder()
        var quoted = false
        var started = false  // so "" still counts as an (empty) word
        for (c in text) {
            when {
                c == '"' -> { quoted = !quoted; started = true }
                c.isWhitespace() && !quoted -> {
                    if (started) words += word.toString()
                    word.clear(); started = false
                }
                else -> { word.append(c); started = true }
            }
        }
        if (started) words += word.toString()
        return words
    }

    /**
     * A Build profile's mods as Raze switches, in load order (later wins):
     *   -file  every pack (.grp, .zip, .pk3, .pk7 or a folder), in order, and a start map's file
     *   -con   a replacement game script (Duke family); Raze takes one, so the last one listed
     *   -def   a definition file (hi-res textures, models); the last one listed
     *   -map   the level to start on, named without its folder because -file puts it in Raze's file list
     * [mods] are full paths; [startMap] is a full path or null.
     */
    fun razeContent(mods: List<String>, startMap: String?): List<String> = buildList {
        fun ext(path: String) = path.substringAfterLast('.', "").lowercase()
        val packs = mods.filter { ext(it) !in setOf("con", "def", "map") } + listOfNotNull(startMap)
        if (packs.isNotEmpty()) { add("-file"); addAll(packs) }
        mods.lastOrNull { ext(it) == "con" }?.let { add("-con"); add(it) }
        mods.lastOrNull { ext(it) == "def" }?.let { add("-def"); add(it) }
        startMap?.let { add("-map"); add(it.substringAfterLast('/')) }
    }
}
