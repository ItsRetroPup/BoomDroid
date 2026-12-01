# T1 walkthrough: the Console button and typing plumbing

T1 builds everything *under* the keyboard: the button that opens the console, the code that types into a game, and the check that notices when the console closes. There's no keyboard on screen yet (that's T2), so for now a debug-only adb command does the typing.

## What you get
- A new button in the pause menu (Select; Select + Start before the T2 fixes), right after **Load a save**:
  - **Console** in UZDoom and Raze games. It closes the menu and drops down the engine's own console.
  - **Cheat codes** in Chocolate Doom, which has no console. It closes the menu, ready for typing cheats straight into the game, like IDDQD on a 1993 PC.
- Android's own keyboard never pops up over a game.
- UZDoom never shows its "keyboard and gamepad at the same time" message box.
- In debug builds, you can type into the game from the Mac:

```bash
adb shell am broadcast -a io.github.itsretropup.boomdroid.debug.TYPE --es text "god" --ez enter true
```

(`--es key BACKSPACE` presses one special key instead: ENTER, BACKSPACE, TAB, UP, DOWN, LEFT or RIGHT.)

## The big idea: pretend to be a real keyboard
When you press **g** on a USB keyboard, SDL (the library under all three engines) passes on two messages:

1. a **text** message, "g was typed", which the UZDoom and Raze consoles read;
2. a **key** message, "the G key went down", then "went up", which Chocolate Doom's cheat codes read (and the consoles use for Enter, Backspace, arrows and Tab).

BoomDroid sends both, in the same order a real keyboard does. Every engine then thinks a keyboard is plugged in, so **no engine code changes**.

## The code, in simple terms

### `Typist.kt` (new)
- `Typist.steps("god")` turns text into the list of messages to send: for each letter, *text*, *key down*, *key up*.
- `keyCodeFor(c)` picks the Android key for a character. Capital letters use their letter's key (the text message carries the capital). Characters you'd need Shift for on a PC (`_`, `(`, `"`) are sent as text only: their key on its own would mean a different character.
- The backtick has no key on purpose: its key opens and closes the console.
- `Special` lists the keys that type nothing (Enter, Backspace, Tab, arrows): only down and up.
- **Timing:** engines read input once per frame. A key that goes down and up inside one frame can be missed, so every message waits its turn on a queue, 40 ms apart. "god" takes about a third of a second.
- The "what to send" part is plain Kotlin, so `TypistTest` checks it on the Mac with no phone.

### `BoomSDLActivity.java` (one new function)
- `typeText(text)` calls SDL's `SDLInputConnection.nativeCommitText(text, 1)`, the same call SDL makes itself when you type on a USB keyboard.
- Why in this Java file: `SDLInputConnection` isn't public. Only code inside SDL's package (`org.libsdl.app`) can reach it, and that's why `BoomSDLActivity.java` lives there.

### `boomdroid_console.cpp` (new, C++)
The console can close without BoomDroid: you press Escape on a real keyboard, or the engine hides it (UZDoom does when a level starts from the title screen or a demo). If BoomDroid didn't notice, the keyboard (from T2) would stay up, and pressing backtick to "close" the console would open it again.

The engine already knows. It keeps a variable called `ConsoleState`: up, falling (opening), down (open) or rising (closing). This file:
- declares the engine's variable (`extern uint8_t ConsoleState;`), so the linker connects it to the real one;
- answers "open?" with `boomdroid_console_open()` (open = down or falling);
- exposes it to Kotlin as `EngineActivity.nativeConsoleOpen()`. Java finds a native function by its spelled-out name: `Java_` + package + class + method.

It joins the game library through each engine's **CMake hook** (`boomdroid.cmake`), the same way Raze already adds `sdl_joystick.cpp`. No engine file is edited. UZDoom and Raze share the file because they share the console code. Chocolate Doom has no console, so it doesn't get it, and BoomDroid never asks it.

### `EngineActivity.kt`
- **The button:** `InGameMenu.Action({ if (hasConsole) "Console" else "Cheat codes" }) { openConsole() }`. The label is a function, so it's worked out when the menu is drawn.
- **`openConsole()`:** closes the menu (the game un-freezes, because the engine has to run to draw its console), then for UZDoom and Raze taps the backtick key with the existing `tapKey()`.
- **`consolePoll`:** every 250 ms while typing, asks `nativeConsoleOpen()`. Once it has seen the console open, the first "closed" answer ends typing mode and logs `Console closed by the game`. If the console never opens within 3 seconds, it gives up.
- **`SDL_ENABLE_SCREEN_KEYBOARD=0`:** an environment variable set before SDL starts, next to the accelerometer fix. SDL reads its settings ("hints") from the environment, and this one stops it popping up Android's keyboard when a console asks for text.
- **The debug receiver:** registered only when the app is *debuggable* (`FLAG_DEBUGGABLE`), so a release build has no back door. It listens for the adb broadcast above and hands the text to the Typist. It's removed in T2.

### Does the game keep running behind the console?
No. UZDoom (`P_CheckTickerPaused`) and Raze (`M_Active`) already pause a single-player game while their console is down, just like for their own menus. So BoomDroid doesn't need to send `pause`, and monsters can't hurt you while you type. On the Thor, the zombiemen in Doom II's first room stayed exactly where they were for half a minute with the console down.

### Settings and bindings
- **`UzDoom.kt` → `joykey_stop_conflict = 0`:** UZDoom has a guard for handheld PCs. If a key and a pad button arrive at the same moment, it switches the keyboard off and shows a message box. BoomDroid's keyboard will send keys while you hold the pad, so the guard is switched off on every launch.
- **Console key binding:** UZDoom binds backtick to `toggleconsole` by default, but BoomDroid's button relies on it, so we write it in anyway (for anyone who unbound it). `CONTROLS_VERSION` goes from 4 to 5, so it's added once. Version 5 *only* adds that one line, so any pad changes you made in UZDoom's menus stay.
- **`Raze.kt`:** `bind ` toggleconsole` joins the commands Raze runs at every launch.

## How to try it
1. Install the debug build and start a UZDoom game. Select: the menu's third button says **Console**. Pick it: the console drops down.
2. On the Mac, run the adb command above with `god`. The console says god mode is on.
3. Type `map map02` (Doom II) the same way. The level loads, and the console stays open (see below).
4. Press Escape on a keyboard (or `adb shell input keyevent KEYCODE_ESCAPE`). The console slides up, and `adb logcat -s BoomDroidConsole` says `Console closed by the game` within half a second.
5. In a Chocolate Doom game the button says **Cheat codes**. Pick it, then send `iddqd` (no `--ez enter`): "Degreelessness Mode On".
6. In a Raze game (Duke Nukem 3D), Console, then `god` + Enter.

## What we found on the Thor (2026-12-01)
| Check | Result |
| --- | --- |
| Menu says Console (UZDoom, Raze) / Cheat codes (Chocolate Doom) | Yes |
| Console opens: Doom II and Heretic (UZDoom), Duke Nukem 3D (Raze) | Yes |
| `god` + Enter (UZDoom, Raze), `iddqd` (Chocolate Doom) | God mode on in all four games |
| `map map02` | Loads MAP02. **The console stays open**, so there's nothing to notice (Raze's `map e1l2` is the same) |
| BoomDroid notices a closed console | Yes: 0.28 s (UZDoom) and 0.15 s (Raze) after Escape |
| Android keyboard | Never shown (`mInputShown=false`) |
| UZDoom's keyboard-and-gamepad message box | Never shown |
| Game behind the console | Paused (UZDoom watched; Raze by its code) |

Why `map` didn't close the console: UZDoom only hides it on a level change when you come from the startup screen, the title level or a demo (`g_level.cpp`). From inside a level, or from Doom II's title picture, it stays down. That's fine for BoomDroid: the poll keeps saying "open", so the keyboard (T2) will simply stay up until you close it.

## What's next
T2 adds the on-screen keyboard itself: letters, quick keys and pad controls, driving this same Typist. It removes the adb command.
