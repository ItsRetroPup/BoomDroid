package io.github.itsretropup.boomdroid.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.system.Os
import org.libsdl.app.SDLActivity
import kotlin.system.exitProcess

/**
 * The screen that runs a C game engine. One screen serves every engine: the launcher says
 * which one in the Intent.
 *
 * We don't write the Kotlin-to-C plumbing ourselves. SDL's own [SDLActivity] (Java, from the
 * SDL submodule) already does it: it creates the drawing surface, loads our .so files,
 * forwards controller input to C, and calls the C `main()` on a background thread. We only
 * fill in the two hooks that say *which* library to run and *with what arguments*.
 *
 * It runs in its own process (`android:process=":engine"` in the manifest), so when the C
 * code exits or crashes, the launcher carries on.
 */
class EngineActivity : SDLActivity() {

    private val engine: Engine
        get() = Engine.valueOf(intent.getStringExtra(EXTRA_ENGINE) ?: Engine.CHOCOLATE_DOOM.name)

    /**
     * The .so files to load, in order. A library has to be loaded after the ones it needs,
     * so SDL2 comes first. SDL calls `main()` in the LAST one.
     */
    override fun getLibraries(): Array<String> = when (engine) {
        Engine.CHOCOLATE_DOOM -> arrayOf("SDL2", "SDL2_mixer", "SDL2_net", "chocolate-doom")
        // UZDoom is one big libuzdoom.so from the uzdoom module, with its own sound code.
        Engine.UZDOOM -> arrayOf("SDL2", "uzdoom")
    }

    /** The words C receives in `main(argc, argv)`, built by [CommandLine]. */
    override fun getArguments(): Array<String> = intent.getStringArrayExtra(EXTRA_ARGS) ?: emptyArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Music fix. Before playing a song, Chocolate Doom writes it to a temporary file and
        // reads it back. It puts that file in the folder named by the TMPDIR environment
        // variable, or /tmp, which Android apps can't write to, so every song was silent.
        // An environment variable is a name=value setting the whole process can read (C reads
        // it with getenv()). It has to be set before super.onCreate, where SDL starts the C code.
        Os.setenv("TMPDIR", cacheDir.absolutePath, true)
        // Any others the launcher asked for (UZDoom needs several: see UzDoom.environment).
        // They travel as "NAME=value" strings, because an Intent carries a list of strings easily.
        for (entry in intent.getStringArrayExtra(EXTRA_ENV).orEmpty()) {
            Os.setenv(entry.substringBefore('='), entry.substringAfter('='), true)
        }
        super.onCreate(savedInstanceState)
    }

    override fun onDestroy() {
        super.onDestroy()
        // C code keeps its global variables for as long as the process lives, and Doom engines
        // assume they start fresh. Ending the engine process when the game closes guarantees
        // the next launch starts clean. Only the ":engine" process ends, not the launcher.
        if (isFinishing) exitProcess(0)
    }

    companion object {
        // Intent keys, prefixed with our package so they can't clash with anyone else's.
        private const val EXTRA_ENGINE = "io.github.itsretropup.boomdroid.extra.ENGINE"
        private const val EXTRA_ARGS = "io.github.itsretropup.boomdroid.extra.ENGINE_ARGS"
        private const val EXTRA_ENV = "io.github.itsretropup.boomdroid.extra.ENGINE_ENV"

        /** The Intent the launcher uses to start [engine] with [args] and [environment]. */
        fun intent(context: Context, engine: Engine, args: List<String>, environment: Map<String, String> = emptyMap()): Intent =
            Intent(context, EngineActivity::class.java)
                .putExtra(EXTRA_ENGINE, engine.name)
                .putExtra(EXTRA_ARGS, args.toTypedArray())
                .putExtra(EXTRA_ENV, environment.map { (name, value) -> "$name=$value" }.toTypedArray())
    }
}
