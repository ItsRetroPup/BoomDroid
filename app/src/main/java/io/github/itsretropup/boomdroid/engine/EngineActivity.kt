package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.ArtSource
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.SecondScreenSetting
import android.content.Context
import android.content.Intent
import android.hardware.input.InputManager
import android.os.Bundle
import java.io.File
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.system.Os
import android.util.Log
import android.view.InputDevice
import android.view.InputEvent
import android.view.Choreographer
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams
import org.libsdl.app.BoomSDLActivity
import org.libsdl.app.TouchPad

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
        // Crispy Doom is built on Chocolate Doom, so it needs the same three SDL libraries.
        Engine.CRISPY_DOOM -> arrayOf("SDL2", "SDL2_mixer", "SDL2_net", "crispy-doom")
        // UZDoom is one big libuzdoom.so from the uzdoom module, with its own sound code.
        Engine.UZDOOM -> arrayOf("SDL2", "uzdoom")
        // Raze is libraze.so from the raze module. It shares SDL2 with the other engines.
        Engine.RAZE -> arrayOf("SDL2", "raze")
        // ECWolf is libecwolf.so from the ecwolf module. Like Chocolate Doom, it plays sound
        // through SDL_mixer (and has network code through SDL_net), so those load first.
        Engine.ECWOLF -> arrayOf("SDL2", "SDL2_mixer", "SDL2_net", "ecwolf")
        // vkQuake is libvkquake.so from the vkquake module. It plays sound through SDL itself.
        Engine.VKQUAKE -> arrayOf("SDL2", "vkquake")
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
        // No Android keyboard. When an engine's console wants text, SDL would normally pop up
        // Android's own on-screen keyboard: made for fingers, hard to use with a pad, and it
        // covers the game. BoomDroid types for you instead (see Typist), so switch SDL's off.
        Os.setenv("SDL_ENABLE_SCREEN_KEYBOARD", "0", true)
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
        val touch = TouchControls(this, Controls.touchLabels(engine, game, layout), onMenu = ::openMenu)
        addContentView(touch, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        touchControls = touch
        // The on-screen keyboard for the top screen (hidden until you choose Console or Cheat
        // codes), between the touch controls and the menu. With the second screen on, a twin of
        // it on the bottom screen is used instead (see SecondScreen).
        typist = Typist(handler, sdlKeys)
        val board = OnScreenKeyboard(this, hasConsole, QuickKeys.forGame(engine, game), typist, onClose = ::closeConsole)
        addContentView(board, board.layoutParams(resources.displayMetrics.heightPixels))
        topKeyboard = board
        menu = InGameMenu(
            this,
            title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
            subtitle = intent.getStringExtra(EXTRA_SUBTITLE).orEmpty(),
            controls = Controls.help(engine, game, layout),
            actions = listOf(
                InGameMenu.Action({ "Resume" }) { closeMenu() },
                InGameMenu.Action({ "Quick save" }) { closeMenu(); tapKey(DashboardButtons.quickSaveKey(engine)) },
                InGameMenu.Action({ "Load a save" }) { closeMenu(); tapKey(KeyEvent.KEYCODE_F3) },
                // "Console" everywhere (F1); in Chocolate Doom it's where you type cheat codes.
                InGameMenu.Action({ "Console" }) { openConsole() },
                InGameMenu.Action({ if (touchShowing()) "Hide touch controls" else "Show touch controls" }) {
                    touchWanted = !touchShowing()
                    refreshTouchControls()
                    closeMenu()
                },
                // Only on devices with a second screen (the Thor): flips it live, and remembers.
                *listOfNotNull(
                    InGameMenu.Action({ "Second screen: " + if (SecondScreenSetting.isOn(this)) "On" else "Off" }) {
                        toggleSecondScreen()
                    }.takeIf { SecondScreenSetting.deviceHasOne(this) },
                ).toTypedArray(),
                InGameMenu.Action({ "Quit game" }, danger = true) { quitToHome() },
            ),
            onBack = ::closeMenu,
        )
        addContentView(menu, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        refreshTouchControls()

        // The bottom screen of dual-screen handhelds: the dashboard, and the keyboard while you
        // type. Shown in onResume. See SecondScreen.
        secondScreen = SecondScreen(
            this, intent.getStringExtra(EXTRA_TITLE).orEmpty(), intent.getStringExtra(EXTRA_SUBTITLE).orEmpty(),
            art, engine, Controls.help(engine, game, layout), game, QuickKeys.forGame(engine, game), typist,
            onCloseKeyboard = ::closeConsole, onButton = ::dashboardButton,
        )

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

    // --- Select opens the menu ------------------------------------------------------------------

    /**
     * Every button press passes through here first, before SDL sends it to the game.
     * Select does nothing in any engine's layout, so we keep it for ourselves: it opens
     * BoomDroid's menu. Start is left to the game (its own menu).
     *
     * The menu opens when Select is *let go*, not when it goes down. That way the press is
     * finished before the menu appears, so the menu never sees half of it. And a Select that
     * closed the on-screen keyboard can't open the menu too: the keyboard took its "down", so
     * its "let go" is swallowed below (keyboardKeysDown), before it gets here.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (startingUp) return true
        if (!::menu.isInitialized) return super.dispatchKeyEvent(event)
        // While the keyboard is open, every pad press goes to it, never the game. A real USB
        // or Bluetooth keyboard still types straight into the game, as it always did.
        if (typingKeyboard?.isOpen == true && fromPad(event)) {
            if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) return false
            if (event.action == KeyEvent.ACTION_DOWN) keyboardKeysDown += event.keyCode
            else if (event.action == KeyEvent.ACTION_UP) keyboardKeysDown -= event.keyCode
            typingKeyboard?.handleKey(event)
            return true
        }
        // A button pressed on the keyboard and let go after it closed (Select, for one): its
        // "let go" belongs to the keyboard too, so it mustn't reach the game.
        if (event.action == KeyEvent.ACTION_UP && keyboardKeysDown.remove(event.keyCode)) return true
        // While the menu is open, every press goes to the menu and none reaches the game.
        // (Volume keys still change the volume.)
        if (menu.visibility == View.VISIBLE) {
            if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) return false
            menu.handleKey(event)
            return true
        }
        if (event.keyCode == KeyEvent.KEYCODE_BUTTON_SELECT) {
            if (event.action == KeyEvent.ACTION_UP) openMenu()
            return true  // the game never sees Select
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
        if (typingKeyboard?.isOpen == true && fromPad(event)) {
            typingKeyboard?.handleMotion(event)
            return true
        }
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
        nativePause()
        menuPausedGame = true
        menu.visibility = View.VISIBLE
        menu.opened()
        // The game is paused now, so one reading of the level stats stays right while the menu is open.
        menu.showStats(readStats(), itemsLabel)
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
     * Presses and releases a keyboard key in the game: F6 is quick save (F8 in ECWolf) and F3
     * is the load menu in every engine. The short gap lets the game, just woken up, see the key go down.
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

    // --- T1: the console --------------------------------------------------------------------------

    /** UZDoom and Raze have a real console. Chocolate Doom has none: there you type cheat codes. */
    private val hasConsole: Boolean
        get() = engine.hasConsole

    private lateinit var typist: Typist

    /** The Typist's messages go straight into SDL, as if from a USB keyboard. */
    private val sdlKeys = object : Typist.Keys {
        override fun text(text: String) = typeText(text)
        override fun down(keyCode: Int) = onNativeKeyDown(keyCode)
        override fun up(keyCode: Int) = onNativeKeyUp(keyCode)
    }

    /**
     * True while you're typing: the console is open (UZDoom, Raze), or you chose Console
     * (Chocolate Doom). In T2 this is when the on-screen keyboard shows.
     */
    private var typing = false
    /** Whether we've seen the console actually open since pressing the console key. */
    private var consoleSeenOpen = false
    /** When we pressed the console key (uptime ms), to give up if it never opens. */
    private var consoleOpenedAt = 0L

    /** The on-screen keyboard on the top screen (OnScreenKeyboard.kt). */
    private var topKeyboard: OnScreenKeyboard? = null
    /** The keyboard you're typing on now: the bottom screen's or the top one's. Null when not typing. */
    private var typingKeyboard: OnScreenKeyboard? = null
    /** Pad buttons pressed while the keyboard was open, whose release we still owe it. */
    private val keyboardKeysDown = mutableSetOf<Int>()

    /** True for a controller (buttons, D-pad, sticks), false for a real keyboard. */
    private fun fromPad(event: InputEvent) =
        event.isFromSource(InputDevice.SOURCE_GAMEPAD) || event.isFromSource(InputDevice.SOURCE_DPAD) ||
            event.isFromSource(InputDevice.SOURCE_JOYSTICK)

    /**
     * The menu's Console button: shows the keyboard and, in UZDoom and Raze,
     * opens the console.
     *
     * The menu closes first and the game un-freezes: the console is drawn by the engine, so the
     * engine must be running. You won't be shot while typing: UZDoom and Raze pause the game by
     * themselves while their console is down (UZDoom's P_CheckTickerPaused, Raze's M_Active),
     * the same as for their own menus. Chocolate Doom has no console and keeps running, as it
     * did in 1993 when you typed a cheat.
     */
    private fun openConsole() {
        closeMenu()
        typing = true
        showTypingKeyboard()
        if (!hasConsole) {
            Log.i(TAG, "Cheat codes: typing straight into Chocolate Doom")
            return
        }
        tapKey(KeyEvent.KEYCODE_GRAVE)  // backtick: toggleconsole in both engines
        consoleSeenOpen = false
        consoleOpenedAt = android.os.SystemClock.uptimeMillis()
        handler.removeCallbacks(consolePoll)
        handler.postDelayed(consolePoll, CONSOLE_POLL_MS)
        Log.i(TAG, "Console key pressed")
    }

    /**
     * Select on the keyboard: hide it, stop typing, and close the console too. We press the
     * console key only if the console really is still open: pressing it on a closed console
     * would open it again.
     */
    private fun closeConsole() {
        stopTyping()
        if (hasConsole && nativeConsoleOpen()) {
            tapKey(KeyEvent.KEYCODE_GRAVE)
            Log.i(TAG, "Keyboard closed; console key pressed to close the console")
        } else {
            Log.i(TAG, "Keyboard closed")
        }
    }

    private fun stopTyping() {
        typing = false
        handler.removeCallbacks(consolePoll)
        typist.cancel()  // anything not typed yet would land in the game
        typingKeyboard?.close()
        typingKeyboard = null
        secondScreen?.showDashboard()
    }

    /**
     * The keyboard goes on the bottom screen when the second screen is showing (the dashboard
     * makes way for it), otherwise across the lower part of the top screen.
     */
    private fun showTypingKeyboard() {
        typingKeyboard = secondScreen?.showKeyboard() ?: topKeyboard?.also { it.open() }
    }

    /**
     * Every quarter second while typing, ask the engine whether its console is still open. It
     * can close without us (Escape on a real keyboard, or the engine hiding it when a level
     * starts from the title screen): then the keyboard hides too.
     */
    private val consolePoll = object : Runnable {
        override fun run() {
            if (!typing) return
            val open = nativeConsoleOpen()
            val now = android.os.SystemClock.uptimeMillis()
            when {
                open -> consoleSeenOpen = true
                consoleSeenOpen -> {
                    Log.i(TAG, "Console closed by the game (noticed by the poll)")
                    stopTyping()
                    return
                }
                now - consoleOpenedAt > (if (engine == Engine.VKQUAKE) QUAKE_CONSOLE_GIVE_UP_MS else CONSOLE_GIVE_UP_MS) -> {
                    Log.w(TAG, "Console never opened")
                    stopTyping()
                    return
                }
            }
            handler.postDelayed(this, CONSOLE_POLL_MS)
        }
    }

    // --- The second screen ---------------------------------------------------------------------------

    private var secondScreen: SecondScreen? = null

    /**
     * The profile's controller layout, passed by the launcher (see [withButtons]), for the
     * Controls lists and the touch buttons' labels. The engine itself was given it in its
     * settings files.
     */
    private val layout: Map<ButtonMap.PadAction, ButtonMap.PadButton?>
        get() = intent.getStringExtra(EXTRA_BUTTONS)?.let(ButtonMap::decode)?.takeIf { it.isNotEmpty() }
            ?: ButtonMap.effective(engine, true, emptyMap())

    /** The profile's box art, passed by the launcher (see [withArt]). */
    private val art: ArtSource?
        get() = intent.getStringExtra(EXTRA_ART_FILE)?.let { java.io.File(it) }?.takeIf { it.isFile }
            ?.let { ArtSource.OnDisk(it, it.lastModified()) }
            ?: intent.getStringExtra(EXTRA_ART_ASSET)?.let { ArtSource.Bundled(it) }

    /**
     * The game is on screen (first start, or back from Home): show the dashboard. If you were
     * typing when you left, the keyboard comes back where it belongs.
     */
    override fun onResume() {
        super.onResume()
        secondScreen?.show()
        // A fresh dashboard each time the bottom screen comes back: give it the pictures again.
        dressDashboard()
        handler.removeCallbacks(statsPoll)
        handler.post(statsPoll)
        mapPollOn = engine.hasLiveMap
        if (mapPollOn) Choreographer.getInstance().postFrameCallback(mapPoll)
        if (typing && typingKeyboard?.isOpen != true) showTypingKeyboard()
    }

    // --- Level stats (milestone S1) -----------------------------------------------------------

    /** The numbers the engine fills in (see LevelStats), reused for every reading. */
    private val statsNumbers = IntArray(7)
    /** The level's name, asked for only when a new level starts (see [readStats]). */
    private var levelName: String? = null
    private var lastSeconds = -1

    /** Wolfenstein 3D counts treasure where the Doom games count items. */
    private val itemsLabel get() = if (engine == Engine.ECWOLF) "Treasure" else "Items"

    /**
     * Asks the engine how the level is going. Null when no level is being played (title screen,
     * end-of-level tally) or the engine library didn't load.
     */
    private fun readStats(): LevelStats? {
        if (mBrokenLibraries) return null
        val inLevel = try {
            nativeStats(statsNumbers)
        } catch (e: UnsatisfiedLinkError) {
            false  // an engine library without the function: just no stats
        }
        if (!inLevel) { lastSeconds = -1; return null }
        // The name only changes with the level, and the level clock starts again from 0 then.
        // So the name is asked for once per level, not twice a second.
        val seconds = statsNumbers[6]
        if (lastSeconds < 0 || seconds < lastSeconds) {
            levelName = try { nativeLevelName() } catch (e: UnsatisfiedLinkError) { null }
            checkWeaponSprites = true
        }
        lastSeconds = seconds
        return LevelStats.from(statsNumbers, levelName)
    }

    /**
     * Twice a second, while the game is on screen: fresh stats for the bottom screen. Reading a
     * few numbers is very cheap, and the dashboard only redraws text that changed.
     */
    private val statsPoll = object : Runnable {
        override fun run() {
            secondScreen?.takeIf { it.isShowing }?.let { screen ->
                screen.showStats(readStats(), itemsLabel)
                if (engine.hasWeaponPictures) updateWeapons(screen)
            }
            handler.postDelayed(this, STATS_POLL_MS)
        }
    }

    // --- Game skin (milestone S2) --------------------------------------------------------------

    /** The game's skin for the bottom screen, once read (see GameSkin); null until then or if off. */
    private var skin: GameSkin? = null
    private var skinRequested = false

    /**
     * Gives a (fresh) dashboard the weapon pictures and the game skin. The skin is read from the
     * game's files once, on a background thread, the first time it's needed. Only for the Doom
     * engines so far, and only if Settings > Second screen > Style is Game.
     */
    private fun dressDashboard() {
        val screen = secondScreen ?: return
        if (!screen.isShowing) return
        screen.showWeaponPictures(weaponPictures)
        skin?.let { screen.applySkin(it); return }
        // Doom, Build and Wolfenstein games have skins; Quake doesn't yet.
        // (A local copy: `game` has a getter, so Kotlin can't be sure it stays the same between reads.)
        val game = game ?: return
        if (skinRequested || game.family == io.github.itsretropup.boomdroid.library.GameFamily.QUAKE || !SecondScreenSetting.gameStyle(this)) return
        skinRequested = true
        val args = arguments
        Thread {
            val folder = intent.getStringExtra(EXTRA_GAME_FOLDER)?.let { File(it) }
            val pk3 = File(filesDir, "ecwolf/ecwolf.pk3")
            val loaded = runCatching { GameSkin.load(game, io.github.itsretropup.boomdroid.library.WadPictures.filesFromArgs(args), folder, pk3) }.getOrNull()
            if (loaded != null) handler.post { skin = loaded; secondScreen?.takeIf { it.isShowing }?.applySkin(loaded) }
        }.start()
    }

    // --- Weapon pictures (milestone S2) --------------------------------------------------------

    private val weaponNumbers = IntArray(11)
    /** The sprite names the pictures were last made for, so they're only made again if they change. */
    private var weaponSpriteNames: List<String>? = null
    private var weaponPictures: Map<Int, android.graphics.Bitmap> = emptyMap()
    private var loadingPictures = false
    /** Set when a new level starts (see [readStats]): time to check the pictures' names again. */
    private var checkWeaponSprites = true

    /**
     * Twice a second with the stats: which weapons you carry, for the dashboard's buttons. Once
     * per level, the names of the weapons' pictures; if they changed (a new game, a mod), the
     * pictures are read from the game's WAD files on a background thread (it takes a moment).
     */
    private fun updateWeapons(screen: SecondScreen) {
        if (mBrokenLibraries) return
        try {
            val inLevel = nativeWeapons(weaponNumbers)
            screen.showWeapons(if (inLevel) weaponNumbers.copyOf(10) else null, weaponNumbers[10])
            if (inLevel && checkWeaponSprites && !loadingPictures) {
                checkWeaponSprites = false
                val names = nativeWeaponSprites()?.map { it.orEmpty() } ?: return
                if (names != weaponSpriteNames && !loadingPictures) {
                    loadingPictures = true
                    val args = arguments
                    Thread {
                        val wads = io.github.itsretropup.boomdroid.library.WadPictures(io.github.itsretropup.boomdroid.library.WadPictures.filesFromArgs(args))
                        val pictures = names.withIndex().mapNotNull { (slot, name) ->
                            // Hacx's pistol has no picture of its own either: it gets the drawn pistol too.
                            val wanted = if (slot == 2 && game == io.github.itsretropup.boomdroid.library.KnownGame.HACX && (name.isEmpty() || name.startsWith("^"))) "^PISG" else name
                            val pic = wads.weaponPicture(wanted) ?: return@mapNotNull null
                            slot to android.graphics.Bitmap.createBitmap(pic.pixels, pic.width, pic.height, android.graphics.Bitmap.Config.ARGB_8888)
                        }.toMap()
                        handler.post {
                            weaponSpriteNames = names
                            weaponPictures = pictures
                            loadingPictures = false
                            secondScreen?.showWeaponPictures(pictures)
                        }
                    }.start()
                }
            }
        } catch (e: UnsatisfiedLinkError) {
            // an engine library without the weapon functions: numbers only
        }
    }

    // --- Live map (milestone S2) --------------------------------------------------------------

    private val playerPosition = FloatArray(3)
    /** When the walls were last fetched (0 = fetch them now). */
    private var wallsAt = 0L
    private var mapPollOn = false

    /**
     * Once per screen refresh (about 60 times a second) while the Map tab is on screen: where
     * you are. Every 2 seconds, the walls too, since the ones you've seen grow as you explore.
     * Not at all while another tab shows, so the engine isn't asked for nothing.
     *
     * Why Choreographer? It's Android's timer for drawing: it calls us just before each new
     * frame of the screen, so the arrow moves exactly once per frame. A plain 100 ms timer moved
     * it only 10 times a second, which looked jumpy (Alex, 2026-12-19).
     */
    private val mapPoll = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!mapPollOn) return
            val screen = secondScreen
            if (screen != null && screen.mapShowing && !mBrokenLibraries) {
                try {
                    val inLevel = nativePlayerPosition(playerPosition)
                    val now = SystemClock.uptimeMillis()
                    if (!inLevel || now - wallsAt >= WALLS_EVERY_MS) {
                        screen.showMapLines(if (inLevel) nativeMapLines() else null)
                        wallsAt = if (inLevel) now else 0L
                    }
                    screen.showPlayer(if (inLevel) playerPosition else null)
                } catch (e: UnsatisfiedLinkError) {
                    return  // this engine has no map functions: stop asking
                }
            } else {
                wallsAt = 0L  // so the walls are fetched straight away when the Map tab comes back
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** A button on the dashboard: a key press in the game, or the console. */
    private fun dashboardButton(action: DashboardButtons.Action) {
        when (action) {
            is DashboardButtons.Action.Key -> tapKey(action.keyCode)
            DashboardButtons.Action.Console -> if (!typing) openConsole()
        }
    }

    /** The pause menu's "Second screen" button: flip the setting, apply it now, and carry on. */
    private fun toggleSecondScreen() {
        val on = !SecondScreenSetting.isOn(this)
        SecondScreenSetting.setOn(this, on)
        if (on) { secondScreen?.show(); dressDashboard() } else secondScreen?.hide()
        closeMenu()
    }

    /**
     * SDL calls these when the game goes to the background (screen off, lid closed, Home) and
     * comes back. SDL pauses its own sound there, but UZDoom and Raze play through OpenAL,
     * which SDL can't touch. Left running, that sound stream keeps Android from letting the
     * device sleep, so we pause it too (see boomdroid_audio.cpp).
     */
    override fun pauseNativeThread() {
        super.pauseNativeThread()
        if (engine.usesOpenAl && !mBrokenLibraries) nativeSetAudioPaused(true)
    }

    override fun resumeNativeThread() {
        if (engine.usesOpenAl && !mBrokenLibraries) nativeSetAudioPaused(false)
        super.resumeNativeThread()
    }

    /** Home, the recent-apps button or quitting: clear the bottom screen. */
    override fun onPause() {
        handler.removeCallbacks(statsPoll)
        mapPollOn = false
        Choreographer.getInstance().removeFrameCallback(mapPoll)
        secondScreen?.hide()
        super.onPause()
    }

    // --- Leaving -----------------------------------------------------------------------------------

    override fun onDestroy() {
        secondScreen?.hide()
        if (::typist.isInitialized) typist.cancel()
        handler.removeCallbacksAndMessages(null)
        if (touchControls != null) getSystemService(InputManager::class.java).unregisterInputDeviceListener(deviceListener)
        super.onDestroy()
        // C code keeps its global variables for as long as the process lives, and Doom engines
        // assume they start fresh. Ending the engine process when the game closes guarantees
        // the next launch starts clean. Only the ":engine" process ends, not the launcher.
        // killProcess rather than exitProcess: exitProcess runs the C libraries' clean-up code on
        // the way out while Android's drawing thread may still be using it, and once in a few
        // quits that aborted with "pthread_mutex_lock called on a destroyed mutex" (0.3.0-test10/11,
        // seen more now the bottom screen redraws every frame). killProcess just ends the process.
        if (isFinishing) android.os.Process.killProcess(android.os.Process.myPid())
    }

    companion object {
        private const val TAG = "BoomDroidConsole"
        /** How often we ask whether the console is still open. */
        private const val CONSOLE_POLL_MS = 250L
        /** How often the bottom screen's level stats are read. */
        private const val STATS_POLL_MS = 500L
        /** How often the Map tab fetches the walls you've seen. */
        private const val WALLS_EVERY_MS = 2_000L
        /** If the console hasn't opened this long after pressing its key, stop waiting. */
        private const val CONSOLE_GIVE_UP_MS = 3_000L
        // vkQuake can take about 5 s to start drawing again after the menu closes (Q4 test), and
        // only reads the console key after that.
        private const val QUAKE_CONSOLE_GIVE_UP_MS = 12_000L

        /**
         * Asks UZDoom or Raze whether its console is open (boomdroid_console.cpp). Only call it
         * for those two: Chocolate Doom's library has no such function.
         */
        @JvmStatic
        private external fun nativeConsoleOpen(): Boolean

        /**
         * Pauses or resumes OpenAL's sound stream (boomdroid_audio.cpp). Only for engines with
         * [Engine.usesOpenAl]: the other libraries have no such function.
         */
        @JvmStatic
        private external fun nativeSetAudioPaused(paused: Boolean)

        /**
         * Fills [out] with the level's 7 stats numbers (see LevelStats) and returns true, or
         * returns false when no level is being played. Every engine library has it
         * (boomdroid_stats.c / .cpp).
         */
        @JvmStatic
        private external fun nativeStats(out: IntArray): Boolean

        /** The level's name ("Entryway"), or null. Every engine library has it too. */
        @JvmStatic
        private external fun nativeLevelName(): String?

        /** The walls the automap would draw, 5 numbers each (see MapView). Chocolate Doom and UZDoom only so far. */
        @JvmStatic
        private external fun nativeMapLines(): FloatArray?

        /** Fills [out] with x, y and facing angle in degrees; false when no level is being played. */
        @JvmStatic
        private external fun nativePlayerPosition(out: FloatArray): Boolean

        /** Fills [out] with 11 numbers: slots 0-9 carried (1) or not, then the slot in your hands. */
        @JvmStatic
        private external fun nativeWeapons(out: IntArray): Boolean

        /** Each slot's picture name ("SHOTA0"), 10 of them; empty for none. */
        @JvmStatic
        private external fun nativeWeaponSprites(): Array<String?>?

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
        /** The game's own folder (Build and Wolfenstein games), for the bottom screen's skin. */
        private const val EXTRA_GAME_FOLDER = "io.github.itsretropup.boomdroid.extra.GAME_FOLDER"
        private const val EXTRA_ART_FILE = "io.github.itsretropup.boomdroid.extra.ART_FILE"
        private const val EXTRA_ART_ASSET = "io.github.itsretropup.boomdroid.extra.ART_ASSET"
        private const val EXTRA_BUTTONS = "io.github.itsretropup.boomdroid.extra.BUTTONS"

        /** Adds the profile's controller [layout] to a game [intent] (F1). */
        fun withButtons(intent: Intent, layout: Map<ButtonMap.PadAction, ButtonMap.PadButton?>): Intent =
            intent.putExtra(EXTRA_BUTTONS, ButtonMap.encode(layout))

        /**
         * Adds the profile's box art to a game [intent], for the second-screen dashboard: a
         * picture file's path, or the name of one bundled in the app.
         */
        fun withArt(intent: Intent, art: ArtSource?): Intent = when (art) {
            is ArtSource.OnDisk -> intent.putExtra(EXTRA_ART_FILE, art.file.absolutePath)
            is ArtSource.Bundled -> intent.putExtra(EXTRA_ART_ASSET, art.name)
            null -> intent
        }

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
            gameFolder: File? = null,
        ): Intent =
            Intent(context, EngineActivity::class.java)
                .putExtra(EXTRA_ENGINE, engine.name)
                .putExtra(EXTRA_ARGS, args.toTypedArray())
                .putExtra(EXTRA_ENV, environment.map { (name, value) -> "$name=$value" }.toTypedArray())
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_SUBTITLE, subtitle)
                .putExtra(EXTRA_GAME, game?.name)
                .putExtra(EXTRA_GAME_FOLDER, gameFolder?.absolutePath)
    }
}
