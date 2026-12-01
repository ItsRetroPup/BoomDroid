package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.KnownGame
import android.content.Context
import android.content.Intent
import android.hardware.input.InputManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.system.Os
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams
import org.libsdl.app.BoomSDLActivity
import org.libsdl.app.TouchPad
import kotlin.system.exitProcess

/**
 * The screen that runs a C game engine. One screen serves every engine: the launcher says
 * which one in the Intent.
 *
 * We don't write the Kotlin-to-C plumbing ourselves. SDL's own SDLActivity (Java, from the
 * SDL submodule) already does it: it creates the drawing surface, loads our .so files,
 * forwards controller input to C, and calls the C `main()` on a background thread. We fill in
 * the hooks that say *which* library to run and *with what arguments*, and add BoomDroid's own
 * layers on top of the game: the in-game menu and the touch controls. (We extend it through
 * BoomSDLActivity, which keeps the game full screen while the menu pauses it.)
 *
 * It runs in its own process (`android:process=":engine"` in the manifest), so when the C
 * code exits or crashes, the launcher carries on.
 */
class EngineActivity : BoomSDLActivity() {

    private val engine: Engine
        get() = Engine.valueOf(intent.getStringExtra(EXTRA_ENGINE) ?: Engine.CHOCOLATE_DOOM.name)

    /** The Build game being played (its controls differ a little), or null for the Doom engines. */
    private val game: KnownGame?
        get() = intent.getStringExtra(EXTRA_GAME)?.let { name -> KnownGame.entries.firstOrNull { it.name == name } }

    /**
     * The .so files to load, in order. A library has to be loaded after the ones it needs,
     * so SDL2 comes first. SDL calls `main()` in the LAST one.
     */
    override fun getLibraries(): Array<String> = when (engine) {
        Engine.CHOCOLATE_DOOM -> arrayOf("SDL2", "SDL2_mixer", "SDL2_net", "chocolate-doom")
        // UZDoom is one big libuzdoom.so from the uzdoom module, with its own sound code.
        Engine.UZDOOM -> arrayOf("SDL2", "uzdoom")
        // Raze is libraze.so from the raze module. It shares SDL2 with the other engines.
        Engine.RAZE -> arrayOf("SDL2", "raze")
    }

    /** The words C receives in `main(argc, argv)`, built by [CommandLine]. */
    override fun getArguments(): Array<String> = intent.getStringArrayExtra(EXTRA_ARGS) ?: emptyArray()

    private lateinit var menu: InGameMenu
    private var touchControls: TouchControls? = null
    /** Shows or hides the touch controls by hand, from the menu. null = automatic. */
    private var touchWanted: Boolean? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        // Music fix. Before playing a song, Chocolate Doom writes it to a temporary file and
        // reads it back. It puts that file in the folder named by the TMPDIR environment
        // variable, or /tmp, which Android apps can't write to, so every song was silent.
        // An environment variable is a name=value setting the whole process can read (C reads
        // it with getenv()). It has to be set before super.onCreate, where SDL starts the C code.
        Os.setenv("TMPDIR", cacheDir.absolutePath, true)
        // Phantom menu input fix. SDL, the library under both engines, offers the tablet's tilt
        // sensor (accelerometer) as if it were a joystick, and UZDoom opens every joystick it
        // is offered. Gravity on a tilted handheld then holds one "stick" off-centre, and the
        // game's menu scrolls by itself, with no button pressed. SDL reads this setting from
        // the environment, so turning it off here, before SDL starts, removes the fake joystick.
        Os.setenv("SDL_ACCELEROMETER_AS_JOYSTICK", "0", true)
        // Any others the launcher asked for (UZDoom needs several: see UzDoom.environment).
        // They travel as "NAME=value" strings, because an Intent carries a list of strings easily.
        for (entry in intent.getStringArrayExtra(EXTRA_ENV).orEmpty()) {
            Os.setenv(entry.substringBefore('='), entry.substringAfter('='), true)
        }
        // The made-up touch controller has to be in place before SDL starts, because SDL picks
        // its controller code once, in super.onCreate. Real controllers are listed first, so the
        // engines still use the built-in pad when there is one.
        TouchPad.install()
        super.onCreate(savedInstanceState)
        if (mBrokenLibraries) return  // SDL couldn't load the engine and is showing its own error

        // Our layers, on top of SDL's game surface. addContentView adds a view over the
        // existing screen instead of replacing it. Touch controls first, so the menu covers them.
        val touch = TouchControls(this, Controls.touchLabels(engine, game), onMenu = ::openMenu)
        addContentView(touch, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        touchControls = touch
        menu = InGameMenu(
            this,
            title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
            subtitle = intent.getStringExtra(EXTRA_SUBTITLE).orEmpty(),
            controls = Controls.help(engine, game),
            actions = listOf(
                InGameMenu.Action({ "Resume" }) { closeMenu() },
                InGameMenu.Action({ "Quick save" }) { closeMenu(); tapKey(KeyEvent.KEYCODE_F6) },
                InGameMenu.Action({ "Load a save" }) { closeMenu(); tapKey(KeyEvent.KEYCODE_F3) },
                InGameMenu.Action({ if (touchShowing()) "Hide touch controls" else "Show touch controls" }) {
                    touchWanted = !touchShowing()
                    refreshTouchControls()
                    closeMenu()
                },
                InGameMenu.Action({ "Quit game" }, danger = true) { quitToHome() },
            ),
            onBack = ::closeMenu,
        )
        addContentView(menu, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        refreshTouchControls()
        // T0 test: a panel on the bottom screen of dual-screen handhelds. See SecondScreenTest.
        secondScreen = SecondScreenTest(this) { tapKey(KeyEvent.KEYCODE_F6) }

        // A controller connected or disconnected mid-game: hide or show the touch controls.
        getSystemService(InputManager::class.java).registerInputDeviceListener(deviceListener, null)

        // Start-up guard: see [startingUp].
        handler.postDelayed({
            startingUp = false
            for (key in LAUNCH_KEYS) onNativeKeyUp(key)
        }, START_GUARD_MS)
    }

    /**
     * True for the first moment after the game screen opens. The launching button press, and
     * D-pad presses made just before it on Home, can land here half-finished: UZDoom then sees
     * a direction "held" with no release and repeats it down its menu (found on the Thor,
     * about one launch in four when you press the D-pad and then A quickly). So for
     * [START_GUARD_MS] we let no button or D-pad through, and then tell the game that the
     * usual buttons are released, so it starts from a clean slate.
     */
    private var startingUp = true

    // --- Select + Start opens the menu ---------------------------------------------------------

    private var selectHeld = false
    /** After Start opened the menu, its "let go" must not reach the game either. */
    private var swallowStartUp = false

    /**
     * Every button press passes through here first, before SDL sends it to the game.
     * Select does nothing in either engine's layout, so we keep it for ourselves: while it's
     * held, Start opens BoomDroid's menu instead of the game's.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (startingUp) return true
        if (!::menu.isInitialized) return super.dispatchKeyEvent(event)
        // While the menu is open, every press goes to the menu and none reaches the game.
        // (Volume keys still change the volume.)
        if (menu.visibility == View.VISIBLE) {
            if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) return false
            menu.handleKey(event)
            return true
        }
        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_SELECT -> {
                selectHeld = event.action == KeyEvent.ACTION_DOWN
                return true
            }
            KeyEvent.KEYCODE_BUTTON_START -> {
                if (event.action == KeyEvent.ACTION_DOWN && selectHeld) {
                    swallowStartUp = true
                    openMenu()
                    return true
                }
                if (event.action == KeyEvent.ACTION_UP && swallowStartUp) {
                    swallowStartUp = false
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /** Which way the D-pad or stick pointed last time: -1 up, 0 centre, 1 down. */
    private var lastMenuDirection = 0

    /**
     * The Thor's D-pad (like many controllers') doesn't send button presses. It reports a "hat":
     * a tiny stick that can only point straight up, down, left or right, delivered as motion
     * events like the thumbsticks. adb's test presses are real key events, which is why the
     * menu worked in testing but not in your hands.
     *
     * While the menu is open we read the hat (and the left stick) here and turn each new
     * push into one cursor step: only when the direction changes, so holding it doesn't race
     * through the list. Everything is swallowed, so nothing moves in the game behind.
     */
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (startingUp) return true
        if (!::menu.isInitialized || menu.visibility != View.VISIBLE) return super.dispatchGenericMotionEvent(event)
        val hat = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val stick = event.getAxisValue(MotionEvent.AXIS_Y)
        val direction = when {
            hat < -0.5f || stick < -0.6f -> -1
            hat > 0.5f || stick > 0.6f -> 1
            else -> 0
        }
        if (direction != 0 && direction != lastMenuDirection) menu.moveBy(direction)
        lastMenuDirection = direction
        return true
    }

    // --- The menu --------------------------------------------------------------------------------

    private var menuPausedGame = false

    override fun holdWindowStyle() = menuPausedGame

    /**
     * Shows the menu and freezes the game. nativePause is what SDL itself calls when you leave
     * the app: the game's thread stops at its next frame and sound pauses, so you can't be
     * shot while choosing. Every nativePause must be matched by one nativeResume.
     */
    private fun openMenu() {
        if (menu.visibility == View.VISIBLE) return
        selectHeld = false
        nativePause()
        menuPausedGame = true
        menu.visibility = View.VISIBLE
        menu.opened()
    }

    private fun closeMenu() {
        if (menu.visibility != View.VISIBLE) return
        menu.visibility = View.GONE
        if (menuPausedGame) {
            menuPausedGame = false
            nativeResume()
        }
    }

    /**
     * Presses and releases a keyboard key in the game: F6 is quick save and F3 is the load
     * menu in both engines. The short gap lets the game, just woken up, see the key go down.
     */
    private fun tapKey(keycode: Int) {
        handler.postDelayed({ onNativeKeyDown(keycode) }, 100)
        handler.postDelayed({ onNativeKeyUp(keycode) }, 180)
    }

    /**
     * Asks the engine to quit the way a PC window's close button does (SDL's "quit" event), so
     * it saves its settings first. UZDoom does this by itself; for Chocolate Doom,
     * boomdroid_input.c turns the event into an immediate quit instead of the "are you sure?"
     * question. When the engine's main() ends, SDL closes this screen, and you're back Home.
     */
    private fun quitToHome() {
        menu.visibility = View.GONE
        if (menuPausedGame) {
            menuPausedGame = false
            nativeResume()
        }
        nativeSendQuit()
        // Safety net: if the engine hasn't quit after 3 seconds, close the screen anyway.
        handler.postDelayed({ if (!isFinishing) finish() }, 3_000)
    }

    // --- Touch controls -------------------------------------------------------------------------

    private fun touchShowing() = touchControls?.visibility == View.VISIBLE

    /** Automatic: touch controls only without a controller, unless you chose in the menu. */
    private fun refreshTouchControls() {
        val show = touchWanted ?: !TouchControls.controllerConnected()
        touchControls?.visibility = if (show) View.VISIBLE else View.GONE
    }

    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refreshTouchControls()
        override fun onInputDeviceRemoved(deviceId: Int) = refreshTouchControls()
        override fun onInputDeviceChanged(deviceId: Int) = refreshTouchControls()
    }

    // --- T0: the second screen ---------------------------------------------------------------------

    private var secondScreen: SecondScreenTest? = null

    /** The game is on screen (first start, or back from Home): show the bottom-screen panel. */
    override fun onResume() {
        super.onResume()
        secondScreen?.show()
    }

    /** Home, the recent-apps button or quitting: clear the bottom screen. */
    override fun onPause() {
        secondScreen?.hide()
        super.onPause()
    }

    // --- Leaving -----------------------------------------------------------------------------------

    override fun onDestroy() {
        secondScreen?.hide()
        handler.removeCallbacksAndMessages(null)
        if (touchControls != null) getSystemService(InputManager::class.java).unregisterInputDeviceListener(deviceListener)
        super.onDestroy()
        // C code keeps its global variables for as long as the process lives, and Doom engines
        // assume they start fresh. Ending the engine process when the game closes guarantees
        // the next launch starts clean. Only the ":engine" process ends, not the launcher.
        if (isFinishing) exitProcess(0)
    }

    companion object {
        /** How long input is ignored after the game screen opens. */
        private const val START_GUARD_MS = 600L
        /** The buttons we tell the game are released once the start-up guard ends. */
        private val LAUNCH_KEYS = intArrayOf(
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B,
        )

        // Intent keys, prefixed with our package so they can't clash with anyone else's.
        private const val EXTRA_ENGINE = "io.github.itsretropup.boomdroid.extra.ENGINE"
        private const val EXTRA_ARGS = "io.github.itsretropup.boomdroid.extra.ENGINE_ARGS"
        private const val EXTRA_ENV = "io.github.itsretropup.boomdroid.extra.ENGINE_ENV"
        private const val EXTRA_TITLE = "io.github.itsretropup.boomdroid.extra.TITLE"
        private const val EXTRA_SUBTITLE = "io.github.itsretropup.boomdroid.extra.SUBTITLE"
        private const val EXTRA_GAME = "io.github.itsretropup.boomdroid.extra.GAME"

        /**
         * The Intent the launcher uses to start [engine] with [args] and [environment].
         * [title] and [subtitle] head the in-game menu ("Classic", "Freedoom 1 · Chocolate Doom").
         */
        fun intent(
            context: Context,
            engine: Engine,
            args: List<String>,
            environment: Map<String, String> = emptyMap(),
            title: String = "",
            subtitle: String = "",
            game: KnownGame? = null,
        ): Intent =
            Intent(context, EngineActivity::class.java)
                .putExtra(EXTRA_ENGINE, engine.name)
                .putExtra(EXTRA_ARGS, args.toTypedArray())
                .putExtra(EXTRA_ENV, environment.map { (name, value) -> "$name=$value" }.toTypedArray())
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_SUBTITLE, subtitle)
                .putExtra(EXTRA_GAME, game?.name)
    }
}
