package io.github.itsretropup.boomdroid.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.system.Os
import io.github.itsretropup.boomdroid.library.Engine
import org.libsdl.app.SDLActivity
import kotlin.system.exitProcess

/**
 * The screen that runs a native (C/C++) game engine: Chocolate Doom (milestone 3), UZDoom
 * (milestone 6) or Raze (the Build games). One screen serves all three: the launcher says
 * which in the Intent.
 *
 * We don't write the Kotlin-to-C plumbing ourselves: SDL's own [SDLActivity] (Java, from
 * the SDL submodule) already does it. It creates the drawing surface, loads our .so files,
 * forwards touch and controller input to C, and calls the C `main()` on a background thread.
 * We only override the hooks that say *which* library to run and *with what arguments*.
 *
 * It runs in its own process (`android:process=":engine"` in the manifest), so when the C
 * code exits or crashes, the launcher keeps running.
 */
class EngineActivity : SDLActivity() {

    private val engine: Engine
        get() = Engine.valueOf(intent.getStringExtra(EXTRA_ENGINE) ?: Engine.CHOCOLATE_DOOM.name)

    /**
     * The .so files to load, in order. A library must be loaded after the ones it needs,
     * so SDL2 comes first and the engine last. The LAST name is the library whose `main()`
     * SDL calls. Chocolate Doom's libraries come from the app module's CMake build; UZDoom
     * is one big libuzdoom.so from the uzdoom module (it has its own sound and music code).
     */
    override fun getLibraries(): Array<String> = when (engine) {
        Engine.CHOCOLATE_DOOM -> arrayOf("SDL2", "SDL2_mixer", "SDL2_net", "chocolate-doom")
        Engine.UZDOOM -> arrayOf("SDL2", "uzdoom")
        Engine.RAZE -> arrayOf("SDL2", "raze")
    }

    /**
     * The arguments C receives in `main(argc, argv)`. This is how the launcher talks to the
     * engine, e.g. "-iwad /data/.../freedoom1.wad" (see [ChocolateDoom.arguments]).
     */
    override fun getArguments(): Array<String> =
        intent.getStringArrayExtra(EXTRA_ARGS) ?: emptyArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Music fix. Before playing a song, Chocolate Doom writes it to a temporary file
        // ("doom.mid") and reads it back. On Linux and macOS that file goes in the folder named
        // by the TMPDIR environment variable, or /tmp if it isn't set. Android has no /tmp
        // that apps can write to, so the write failed and every song was silent.
        //
        // An environment variable is a name=value setting every program in a process can read;
        // C reads it with getenv(). Os.setenv sets it for this whole process, which includes the
        // C engine, so it must happen before super.onCreate, where SDL starts the C code.
        // cacheDir is the app's own scratch folder: always writable, and Android may empty it
        // when storage runs low, which is fine for a file we rewrite for every song.
        Os.setenv("TMPDIR", cacheDir.absolutePath, true)
        // Any other variables the launcher asked for (UZDoom needs several: see UzDoom.environment).
        // They come as "NAME=value" strings, because an Intent can carry a list of strings easily.
        for (entry in intent.getStringArrayExtra(EXTRA_ENV).orEmpty()) {
            Os.setenv(entry.substringBefore('='), entry.substringAfter('='), true)
        }
        super.onCreate(savedInstanceState)
    }

    override fun onDestroy() {
        super.onDestroy()
        // C code keeps its global variables in memory for as long as the process lives, and
        // Doom engines assume they start fresh every time. Ending the engine process when the
        // screen closes guarantees the next launch starts clean. Only the ":engine" process
        // ends; the launcher is a different process and is not affected.
        if (isFinishing) exitProcess(0)
    }

    companion object {
        // Intent keys. Prefixed with our package so they can't clash.
        private const val EXTRA_ARGS = "io.github.itsretropup.boomdroid.extra.ENGINE_ARGS"
        private const val EXTRA_ENGINE = "io.github.itsretropup.boomdroid.extra.ENGINE"
        private const val EXTRA_ENV = "io.github.itsretropup.boomdroid.extra.ENGINE_ENV"

        /** Builds the Intent the launcher uses to start [engine] with [args] and [environment]. */
        fun intent(
            context: Context,
            engine: Engine,
            args: List<String>,
            environment: Map<String, String> = emptyMap(),
        ): Intent =
            Intent(context, EngineActivity::class.java)
                .putExtra(EXTRA_ENGINE, engine.name)
                .putExtra(EXTRA_ARGS, args.toTypedArray())
                .putExtra(EXTRA_ENV, environment.map { (name, value) -> "$name=$value" }.toTypedArray())
    }
}
