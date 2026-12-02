# T3 walkthrough: the second screen for real

T3 turns T0's test panel into a proper second screen. While you play, the Thor's bottom screen shows a **dashboard** of big touch buttons. When you open the console (or Cheat codes), the bottom screen **becomes the keyboard**, and the top screen keeps the whole game and console in view. A switch in Settings and one in the pause menu turn it all off.

## What you get
- **The dashboard** (bottom screen, while you play):
  - **At the top:** the profile's box art, its name and game, the clock and the battery.
  - **Buttons tab:**
    - weapon slots 1 to 7 (Build games also get 8, 9 and 0);
    - **Quick save**, **Load**, **Map**;
    - **Console** (in Chocolate Doom it's for cheat codes; the button said Cheat codes before F1);
    - **Game menu**.
  - **Controls tab:** the same controller list as the pause menu.
- **The keyboard moves down.** Console (from the pause menu or the dashboard) puts T2's keyboard on the whole bottom screen. The pad works exactly as in T2, and touch works too. Select (or a console that closes itself) brings the dashboard back.
- **Dimming.** After 2 minutes without a touch the dashboard fades to 30%, because both Thor screens are OLED and a still picture can burn in. The next touch only brightens it: it doesn't press the button under your finger.
- **On / Off:**
  - Settings → Second screen (only on devices that have one).
  - Pause menu → Second screen: On/Off, which applies at once and is remembered.
  - Off leaves the bottom screen to the Thor, and the keyboard goes back across the lower 45% of the top screen.
- **T0's test panel is gone.**

## The code, in simple terms

### `SecondScreenSetting.kt` (new, library)
The on/off switch, stored as the word "on" or "off" in a one-line file, `files/settings/second-screen`.

Why not SharedPreferences, like the Freedoom switch? The game runs in its own process (`:engine`), separate from the launcher. SharedPreferences keeps a copy in each process's memory, so if you change it in a game, the launcher might keep showing the old value. A file that both sides read fresh every time can't get out of step.

It also has `secondDisplay()` (the T0 way of finding the bottom screen: any display that isn't number 0 and isn't private) and `deviceHasOne()`, which decides whether Settings shows the switch.

### `DashboardButtons.kt` (new, plain Kotlin)
The dashboard's buttons as data, like QuickKeys. Each is a key press the app already knows how to send with `tapKey()`:

| Button | Key |
| --- | --- |
| 1 to 7 (and 8, 9, 0 in Build games) | the number keys: weapon slots |
| Quick save / Load | F6 / F3, as in the pause menu |
| Map | Tab, the automap in all three engines |
| Game menu | Escape |
| Console | not a key: it opens BoomDroid's keyboard |

`DashboardButtonsTest` checks the list.

### `Dashboard.kt` (new, the view)
Plain Android Views in the Big Screen style, like the pause menu.
- **Sizing:** sizes use `u`, worked out from the *bottom* screen's height, because the view is made with the second screen's own context.
- **Buttons:** each one is a `StateListDrawable`, a background with two looks, so it flashes white while your finger is on it.
- **Clock and battery:** update every 15 seconds. The battery comes from Android's last battery report (a "sticky" broadcast you can read at any time).
- **Box art:** decoded on a background thread with the launcher's own `Art.decode`.
- **Dimming:** `onInterceptTouchEvent` sees every touch before the buttons do. If the dashboard is dim, it wakes it and keeps that touch for itself.

### `SecondScreen.kt` (new, replaces `SecondScreenTest.kt`)
Owns the window on the bottom screen: a `Presentation`, as T0 proved.
- **Never takes focus:** the window is `FLAG_NOT_FOCUSABLE`, so the controller always stays with the game.
- **Two views in one window:** inside is a dashboard *and* a keyboard. `showKeyboard()` and `showDashboard()` swap which one is visible.
- **A second keyboard:** it's a twin of the top one, made with the bottom screen's context so its keys are sized for that screen. EngineActivity passes it the pad presses, the same way it does for the top one.
- **Lifecycle:** `show()` does nothing when the setting is Off. `hide()` runs on Home or Quit, and when the display goes away.

### `EngineActivity.kt`
- **`typingKeyboard`:** the keyboard you're typing on now, bottom or top. Every pad press goes to it while it's open.
- **`showTypingKeyboard()`:** uses the bottom keyboard when the second screen is showing, otherwise the top one.
- **`stopTyping()`:** brings the dashboard back.
- **`dashboardButton()`:** turns a dashboard touch into `tapKey(...)`, or opens the console.
- **`toggleSecondScreen()`:** the pause menu's new button. It flips the setting, shows or hides the bottom screen at once, and closes the menu.
- **Coming back from Home** while typing puts the keyboard back where it belongs.
- **Box art:** arrives with the game's Intent (`withArt()`, called from `Play.kt`) as a file path, or the name of a picture bundled in the app.

### `InGameMenu.kt`
On a device with a second screen, the menu has seven buttons. That didn't fit: "Quit game" fell off the bottom of the Thor's screen. With more than six buttons they're now a little slimmer and closer together.

### `SettingsScreen.kt`
A **Second screen** heading and switch, shown only when `deviceHasOne()`. It reads the file fresh each time Settings opens, so a change made in a game shows up.

## What we found on the Thor (2026-12-01)
| Check | Result |
| --- | --- |
| Dashboard shows name, art, clock, battery | Yes, for Chex (UZDoom), Doom (Chocolate Doom) and Blood (Raze) |
| UZDoom buttons | 1 (spoon) and 2, Map (automap), Quick save ("Game saved"), Load (load menu), Game menu, Console |
| Chocolate Doom buttons | 1, Map, Quick save (asks for a slot the first time, as in 1993), Load, Game menu, Cheat codes |
| Raze buttons | 3 (sawed-off, after `give all`), Map, Quick save (save screen), Load, Game menu, Console |
| Console moves the keyboard down | Yes. `god` by pad and `fly` by touch on the bottom screen, then Select brought the dashboard back |
| Pause menu → Second screen: Off | Bottom screen back to the Thor; keyboard on the top screen; still Off in the next game and in Settings |
| Settings switch | Off → On in Settings, and the next game had the dashboard again |
| Dimming | After 2 minutes untouched it faded to 30%; a touch on Map only brightened it (no automap) |
| Focus | Stayed on the game (display 0) after every touch on the bottom screen |

adb can't fake the real controller, so the pad itself (D-pad, sticks, buttons) while using the bottom screen needs checking by hand.

## What's next
T4: the bigger logo, polish and the version number.
