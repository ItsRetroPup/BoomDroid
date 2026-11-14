package io.github.itsretropup.boomdroid.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.system.Os
import org.libsdl.app.SDLActivity
import kotlin.system.exitProcess

/**
 * The screen that runs the native (C) game engine: Chocolate Doom, from milestone 3.
 *
 * We don't write the Kotlin-to-C plumbing ourselves: SDL's own [SDLActivity] (Java, from
 * the SDL submodule) already does it. It creates the drawing surface, loads our .so files,
 * forwards touch and controller input to C, and calls the C `main()` on a background thread.
 * We only override the three hooks that say *which* library to run and *with what arguments*.
 *
 * It runs in its own process (`android:process=":engine"` in the manifest), so when the C
 * code exits or crashes, the launcher keeps running.
 */
class EngineActivity : SDLActivity() {

    /**
     * The .so files to load, in order. A library must be loaded after the ones it needs,
     * so SDL2 comes first and the engine last. The LAST name is the library whose `main()`
     * SDL calls. CMake builds all four (see app/src/main/cpp/CMakeLists.txt).
     */
    override fun getLibraries(): Array<String> =
        arrayOf("SDL2", "SDL2_mixer", "SDL2_net", "chocolate-doom")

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
        /** Intent key for the argument list. Prefixed with our package so it can't clash. */
        private const val EXTRA_ARGS = "io.github.itsretropup.boomdroid.extra.ENGINE_ARGS"

        /** Builds the Intent the launcher uses to start this screen with [args]. */
        fun intent(context: Context, args: List<String>): Intent =
            Intent(context, EngineActivity::class.java)
                .putExtra(EXTRA_ARGS, args.toTypedArray())
    }
}
