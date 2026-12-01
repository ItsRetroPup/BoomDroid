# T2 walkthrough: the on-screen keyboard

T2 puts a real keyboard on screen. Pick **Console** (UZDoom, Raze) or **Cheat codes** (Chocolate Doom) in the pause menu, and BoomDroid's own keyboard slides up over the lower 45% of the screen. You can type with the pad, by touch, or both. Everything it types goes through T1's Typist, so the engines think a USB keyboard is plugged in.

## What you get
- **A row of quick keys** on top: one press types a whole command. They scroll sideways when there are more than fit.
  - UZDoom: god, buddha, noclip, fly, notarget, give all, kill monsters, freeze, resurrect, then **map** and **summon**, which wait for you to type the rest.
  - Raze: god, noclip, give all, then **map**.
  - Chocolate Doom: IDDQD, IDKFA, IDFA, No clip, IDDT, IDCHOPPERS, IDMYPOS, then **IDCLEV**, **IDMUS** and **IDBEHOLD**, which wait for digits or a letter.
- **Letters** in QWERTY order, with numbers on top, Shift and Backspace.
- **?123** swaps to a symbols page: `- _ = + . , / " ' ; : ( ) [ ] < > ! ? * #`.
- **Bottom row:** ?123, Tab (finish a word), a wide Space, ↑ ↓ (command history), Enter.
- **Chocolate Doom only:** a strip above the keys shows what you've typed so far, because the game shows nothing until a cheat works. It clears after Enter or 3 seconds without typing.
- A hint line along the bottom reminds you of the pad buttons.

### Pad controls
| Button | Does |
| --- | --- |
| D-pad or left stick | Move the highlight (hold to repeat) |
| A | Press the highlighted key |
| B | Backspace (hold to repeat) |
| X | Space |
| Y | Shift (for one letter) |
| LB / RB | Earlier / later command in the history |
| Start | Enter |
| Select | Close the keyboard and the console |

Touch works at the same time. A real USB or Bluetooth keyboard still types straight into the game.

## The code, in simple terms

### `KeyboardLayout.kt` (new, plain Kotlin)
The keys as data: rows of `Key(label, action, width)`. An action is one of: type a character, press a special key (Enter, Backspace, Tab, arrows), Shift, or switch page.

Chocolate Doom gets a shorter bottom row, because three keys would do something else there:
- **Space** is Doom's "use" key: it would open doors.
- The **arrows** would walk the player.
- **Tab** has nothing to finish (and is the automap key).

So Chocolate Doom's bottom row is just ?123 and Enter, and X and LB/RB do nothing there.

Because it's only data, `KeyboardLayoutTest` checks it on the Mac in a second.

### `QuickKeys.kt` (new, plain Kotlin)
The pill lists per engine. A `QuickKey` has a label, the text to type, whether it waits for a value, and whether to press Enter after it.
- Console commands press Enter when they're complete. Ones that wait (map, summon) type "map " with a space and stop.
- Cheats never press Enter or add a space: Doom reads cheats letter by letter, and IDCLEV takes its digits straight after (IDCLEV13).
- The no-clip cheat changed name between games: Doom (and Freedoom 1) use **IDSPISPOPD**, while Doom II, TNT, Plutonia and Freedoom 2 use **IDCLIP**. To know which game is running, the launcher now passes it to the game screen for the Doom engines too (one line in `Play.kt`; it already did for Raze).

`QuickKeysTest` checks, for example, that Doom II gets IDCLIP.

### `OnScreenKeyboard.kt` (new, the view)
Built like the pause menu, for the same two reasons:
- **Plain Android Views**, because SDL's game screen can't host Compose easily.
- **Its own cursor** (`row`, `col`), because the game screen is in "touch mode", where Android won't move focus with a D-pad. The keyboard paints the white highlight itself.

How the parts work:
- **Rows:** row 0 is the quick-key pills; the rest are the keyboard rows. Every row is laid out on 11 key-widths, so shorter rows sit centred like a real keyboard.
- **Moving up and down** lands on the key nearest the same spot (`nearest()`), because rows have different numbers of keys.
- **Holding to repeat:** pad buttons don't repeat by themselves, so `repeat()` does the action once, waits 400 ms, then repeats every 90 ms until you let go. The D-pad, the stick and B all use it.
- **The Thor's D-pad is a "hat":** it arrives as motion events, not key presses. `handleMotion()` reads the hat and the left stick, works out a direction, and starts or stops the repeat when the direction changes.
- **Shift is one-shot:** it lights up, the letters show as capitals, and it turns off after the next letter (like a phone keyboard).
- **Touch:** every key and pill also has a normal click listener that moves the highlight there and presses it.

### `EngineActivity.kt`
- **Building it:** the keyboard is added between the touch controls and the pause menu, at the bottom 45% of the screen (`layoutParams()`).
- **Who gets the pad:** while the keyboard is open, `dispatchKeyEvent` and `dispatchGenericMotionEvent` send every pad event to it and none to the game. `fromPad()` tells a pad from a real keyboard by the event's source (gamepad, D-pad or joystick), so a USB keyboard still reaches the game.
- **No leaking releases:** a button pressed while the keyboard was open (Select, for example) is remembered until it's let go, so its release can't reach the game after the keyboard closes.
- **`openConsole()`:** shows the keyboard, then presses backtick as in T1.
- **`closeConsole()` (Select):** hides the keyboard, cancels anything not yet typed, and presses backtick to close the console, but only if the engine says the console is still open (pressing it on a closed console would open it again).
- **The 250 ms poll from T1** now hides the keyboard when the console closes by itself.
- **The T1 adb typing command is gone**, as the plan said.

## What we found on the Thor (2026-12-01)
| Check | Result |
| --- | --- |
| Every pad control | D-pad, A, B, X, Y, LB, Start and Select all did their job, using adb's pad presses |
| Holding repeats | A held B deleted 2 characters, and a held D-pad moved 2 pills, within adb's half-second long-press |
| Touch alongside the pad | Typed `fly` by touch, then pressed Start on the pad: "You feel lighter" |
| UZDoom quick keys | god, buddha, noclip, fly, notarget, give all, kill monsters, freeze and resurrect all ran |
| Raze quick keys | god ("God Mode: ON"), noclip ("Clipping: OFF"), give all ("Giving Everything!"), map. **None dropped** |
| Chocolate Doom cheats | IDDQD, IDKFA, IDFA, IDSPISPOPD (Doom), IDCLIP (Doom II), IDCHOPPERS and IDMYPOS showed their messages. IDDT has no message in the original game, so it's untested |
| Value quick keys wait | `summon ` + doomimp summoned an imp; `map ` + map03 loaded MAP03; Raze `map ` + e1l2 loaded E1L2; IDBEHOLD + s, IDMUS + 12 |
| IDCLEV then 1, 3 in Doom | Warped to **E1M3: Toxin Refinery** |
| LB / RB history | LB brought back `fly`, then `god` (UZDoom) and `map e1l2` (Raze) |
| Select | Closed the keyboard and the console. The next press (Y, then keyboard Tab) reached the game |
| Android keyboard | Never shown |
| Unit tests | KeyboardLayoutTest 5/5, QuickKeysTest 6/6 (after the fixes), all 90 app tests pass |

Two things we learned:
- **`kill monsters` closes UZDoom's console by itself:** the `kill` command ends with `C_HideConsole()`. The poll noticed and the keyboard hid, which is exactly the "console closed by itself" case T1 built for.
- **adb can't fake the real controller:** SDL ignores adb's made-up pad buttons, and the Thor's D-pad hat can't be sent at all. So the D-pad, stick and hold-repeat need checking by hand.

## How to try it
1. Start a UZDoom game. Select, then Console. The keyboard appears with the highlight on Q.
2. D-pad up twice to the pills, then A on **god**.
3. Type `fly` with the D-pad and A, or by tapping, then Start.
4. LB brings back `fly`. B deletes it, holding B deletes faster.
5. Select: the keyboard and the console both close. Play on.
6. In a Chocolate Doom game: Select, then Console (called Cheat codes before F1). Pick **IDCLEV**: the cursor jumps to 1. Press 1 and 3 (Doom) or 0 and 3 (Doom II).

## Fixes after Alex's first test (2026-12-01)

### 1. IDCLEV seemed to do nothing
**What was going on.** Chocolate Doom's cheats work like the 1993 game: after IDCLEV, the game takes **the very next two keys you press** as the episode and map, whatever they are. It never says "wrong", it just ignores a bad value. With a pad, the trouble was the journey from the IDCLEV pill to the numbers:
- D-pad down from the pill lands on **7**, and getting to **1** and **3** takes several presses and a few seconds.
- After 3 seconds the strip cleared "IDCLEV" away, so it *looked* cancelled.
- Any stray A on the way (a 7, or a letter) became the episode, and the game silently ignored the cheat.

Typed by touch, or with the cursor already on the numbers, IDCLEV always worked on the Thor (Alex's own Doom profile: E1M3, then E1M2). So the code typed the right keys; the keyboard just made it easy to spoil the value without noticing.

**The fix** (`QuickKeys.kt`, `OnScreenKeyboard.kt`):
- A cheat pill that waits now says how much it waits for: IDCLEV and IDMUS 2 digits, IDBEHOLD 1 letter (`valueLength`, `valueIsDigits`, `valueHint`).
- Pressing it moves the cursor straight to the right place: **1** for digits, the letters for IDBEHOLD.
- The strip stays up while it waits and shows what's left: `IDCLEV _ _ · episode, map (e.g. 1 3)`, then `IDCLEV1 _`, then `IDCLEV12`. (Doom II says "map number (e.g. 0 7)".)
- Backspace or Enter while it waits spoils the cheat in Doom (the game can't take a key back), so the strip clears to show it's been dropped.

Checked on the Thor with the pad: IDCLEV 1 2 went to E1M2: Nuclear Plant. IDMUS 1 3 said "Music change", and IDBEHOLD S said "Power-up toggled".

### 2. Select alone opens the pause menu
Before, you held Select and pressed Start. Now **Select** on its own opens BoomDroid's menu, and Start is left to the game's own menu.
- **`EngineActivity.dispatchKeyEvent`:** the menu opens when Select is **let go**, not when it goes down. The whole press is finished before the menu appears, so the menu never sees half of it.
- **No double action:** when the keyboard is open, Select closes it on the way *down*. Its "let go" is then swallowed (the `keyboardKeysDown` list from T2), so the same press can't also open the menu.
- **In the menu,** Select closes it again, like B (`InGameMenu.handleKey`). Start in the menu still does nothing, as before.
- **The words** in the menu's Controls panel say "Select — This menu" (`Controls.kt`), and `ControlsTest` checks it for every engine.
- **The D-pad hat** needed no change: the menu was always opened by a button, never by the D-pad.

Checked on the Thor:
- Select opened the menu, Select again closed it, and Start in the menu did nothing.
- In Chocolate Doom and UZDoom, Select with the keyboard open closed the keyboard (and the console) without opening the menu.
- Start on the keyboard still pressed Enter.

## What's next
T3 moves the keyboard to the Thor's bottom screen when the second screen is on, adds the dashboard and the on/off switch, and removes T0's test panel.
