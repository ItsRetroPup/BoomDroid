# T0 walkthrough: proving the second screen

T0 is a throwaway test. It answers one question before we build anything real for the bottom screen: can BoomDroid draw on the Thor's second display while a game runs, without stealing the controller from the game?

## What you get
- When a game starts, the **bottom screen** shows a dark panel with "BoomDroid second screen" and one button, **Quick save (F6)**.
- Touching the button quick-saves, the same as "Quick save" in the in-game menu.
- Pressing Home, or quitting the game, clears the bottom screen. Coming back to the game shows the panel again.
- On a phone with one screen nothing happens (the log just says no second display was found).

## The code, in simple terms

### `SecondScreenTest.kt` (new)
- **Presentation.** Android's built-in way to say "my screen owns a window on that other display". It's a dialog that you give a `Display` instead of letting Android pick the main one. That's the whole trick: no second Activity, no extra process.
- **Finding the bottom screen.** `DisplayManager.displays` lists every display. The main screen is always id 0 (`Display.DEFAULT_DISPLAY`), so we take the first one that isn't 0 and isn't marked private (private displays belong to other apps, like a casting session).
- **`FLAG_NOT_FOCUSABLE`.** The most important line. Android sends key presses, including the controller's buttons, to the window that has *focus*. On recent Android versions, touching a window on another display can move focus there. This flag says "this window never takes focus", so the pad keeps talking to the game on the top screen even right after you touch the bottom one. The button is also set `isFocusable = false` for the same reason.
- **Logging the size.** `getRealSize` gives the bottom panel's full size in pixels. It's written to logcat under the tag `BoomDroidT0`, together with the list of all displays. We need the real numbers to design the T1 layout.
- **Cleaning up.** `hide()` dismisses the panel. A `DisplayListener` also calls it if the display disappears (for example when the bottom screen is switched off), so we never hold a window on a display that's gone.

### `EngineActivity.kt` (small change)
- `onCreate` makes a `SecondScreenTest` and hands it `tapKey(KEYCODE_F6)`, the same helper the in-game menu's "Quick save" uses. That's why the button needs no new game code: it just presses F6 for you.
- `onResume` shows the panel: this runs when the game first appears and each time you come back from Home.
- `onPause` hides it: this runs when you press Home, open recent apps, or quit. `onDestroy` hides it too, as a safety net.

Showing in `onResume` and hiding in `onPause` is a common Android pattern: "only draw on the second screen while my screen is actually in front".

## How to try it
1. Install the build and start any game.
2. Look at the bottom screen: the panel should be there.
3. Play with every button, D-pad, sticks, triggers.
4. Touch the bottom screen (empty area first, then the button). The game should say it saved.
5. Play again with every button. Nothing should have stopped working.
6. Press Home: the bottom screen goes back to what it showed before. Return to the game: the panel comes back. Quit the game: the panel is gone.

To see the logged size: `adb logcat -s BoomDroidT0`.

## What we measured on the Thor (2026-12-01)
- The bottom screen is **display 4, "Screen-2": 1240 × 1080 px** (landscape, the same 369 dpi as the top), 120 Hz. Android marks it as a presentation display, so it is exactly what `Presentation` is meant for.
- Touching the bottom screen (empty space and the button) left focus on display 0, the game.
- The button quick-saved ("GAME SAVED" in UZDoom).
- Home, and Quit game from BoomDroid's menu, both gave the bottom screen back to the Thor's own app list. Coming back to the game showed the panel again.

## What's next
If all of that works, T1 replaces the test panel with a real layout sized to the numbers in the log. If touching the bottom screen breaks the pad, the fallback is a second Activity launched on that display with `ActivityOptions.setLaunchDisplayId`, which is a bigger change.
