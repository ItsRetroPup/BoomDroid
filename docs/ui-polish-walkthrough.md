# Walkthrough: UI polish

**Goal:** make BoomDroid look and feel like a console launcher (Daijishō, ES-DE, Steam Big
Picture were the inspiration), mixing retro and modern:
- a Doom-style font for the logo and headings, and a clean one for everything else;
- an accent colour for each game, or one colour you pick;
- three ways to show your games: list, cards or grid;
- a home page with your pinned profiles (a Brutal Doom shortcut, say);
- menu sounds and animated highlights;
- a "BD" app icon.

## The big picture

```
 BOOMDROID                                   A select
 PINNED   [Brutal Doom ] [Sigil      ]          <- one press to play
 GAMES    [FREEDOOM ] [ DOOM II ] [ HERETIC ]   <- List, Cards or Grid (Settings)
 [Import files]           [Settings]
```

Settings:
```
 ACCENT COLOUR    (rainbow) (orange) (red) (yellow) ...   rainbow = "Game colours"
 GAME LIST VIEW   [List] [Cards] [Grid]
 SOUND            Menu sounds  ON
 STORAGE          Data folder  CHANGE     (the wizard; this used to be on the game list)
 ABOUT            version and licences
```

## New words

- **Font family**: the files of one font, one per weight (regular, bold...). Compose picks the
  right file when you ask for `FontWeight.Bold`.
- **SIL Open Font License (OFL)**: a free licence for fonts. You may ship the font inside an app
  if you include the licence text, and you may not sell the font on its own.
- **CompositionLocal**: a value handed down to everything drawn inside it, without passing it
  through every function. We use two: the accent colour and the menu sounds.
- **Animation spec**: *how* a value moves to its target. `tween(150)` is a straight 150 ms
  slide. `spring(...)` behaves like a spring: it overshoots a little and settles, which feels
  lively. `infiniteRepeatable` keeps going back and forth forever.
- **SoundPool**: Android's player for short sound effects, loaded into memory so they play
  instantly.

## Why New Rocker, and not "the Doom font"?

The lettering in Doom's logo belongs to id Software, and the fan-made copies online are
"free for personal use", which doesn't allow shipping them in an app anyone can download.
So we use New Rocker, a heavy, flared "metal" font under the OFL, and give it the look in
code: a fire gradient (pale yellow, the accent colour, dark red) and a hard shadow. Swapping
fonts later is one line in `Theme.kt`.

## File by file

### Fonts: `res/font/` and `assets/licenses/` (new)
New Rocker (one file) and Barlow (four weights). File names in `res/` must be lower case with
underscores, because Android turns each into an id like `R.font.new_rocker`. The two licence
texts ship inside the APK, as the OFL asks.

### `settings/UiSettings.kt` (new)
Plain Kotlin, tested by `UiSettingsTest` (7 tests):
- `LibraryView`: List, Cards, Grid.
- `AccentChoice`: "Game colours", then fixed colours. A colour is a number like `0xFFE5342B`:
  `FF` (fully opaque), then red `E5`, green `34`, blue `2B`, each from `00` to `FF`.
- `UiSettings`: all of the choices plus `pins`, the pinned profiles' ids in order.
  `togglePin` pins at the end, or unpins.
- Pins are saved as text like `"12,5,9"`, and read back skipping anything damaged.
- `enumOrDefault`: reads a saved name like `"GRID"` back into the enum. An unknown name falls
  back to the default instead of crashing, which matters if a later version adds a colour and
  you then install an older one.

### `settings/SettingsStore.kt` (new)
Saves `UiSettings` in SharedPreferences, the same settings file as the data folder. Enums are
saved by *name*, not position: if we reorder the colour list later, saved choices still mean
the same thing.

**Why not the database?** Pins could be a column in the profiles table, but that needs a
database migration (like milestone 5's) for a tiny list. A deleted profile's pin is simply
skipped when the home page draws, and removed when you delete the profile.

### `ui/theme/Theme.kt` (changed)
- `DoomFont` and `BodyFont`, and `BoomTypography`: Material's text styles with our fonts.
  "display" and "headline" styles use the Doom font; "title", "body" and "label" use Barlow.
- `LocalAccent`, `Accent` and `WithAccent`. Every component asks `Accent` for its colour
  instead of using orange directly. So `WithAccent(red) { ListCard(...) }` draws a red card,
  and the same card code serves every game.
- `fireBrush`: the logo gradient for any accent colour. `lerp(a, b, 0.3f)` mixes colours: 70%
  `a`, 30% `b`.
- `BoomDroidTheme(accent)` now takes the accent, so Material's own parts (the progress bar,
  the text box when renaming) match it too.

### `ui/GameArt.kt` (new)
Each game's colour (Doom red, Heretic green, Hexen purple...) and its tile name ("Final Doom"
over "TNT"). `accentFor(choice, game)` is the one rule: the game's colour if you chose "Game
colours", otherwise your colour. Box art will replace the plain tiles in phase 2.

### `ui/Components.kt` (changed)
- **`highlight()`**, the animated focus. Three values follow the cursor:
  - the size grows to 103% with a spring (it overshoots slightly, then settles);
  - the background fades towards the accent colour over 150 ms;
  - the border pulses between bright and faint every 0.8 s.

  `animateFloatAsState(target)` does the work: whenever the target changes, it moves the value
  there smoothly, redrawing each frame. Only the focused item runs the pulse, so a long list
  doesn't animate every row.
- **`glow`**: a coloured shadow under the focused item (Android 9 and newer can colour shadows).
- **`selectable`** now plays the sounds: a tick when the cursor arrives, a chirp on A.
- **The first item keeps the cursor** for the first second after a screen opens, until you
  press something. On the Duo's first test the cursor wandered off to the fifth game tile by
  itself as the app started. Now, if anything moves it before you've pressed a button, it comes
  back. It only counts presses since *this screen* opened (`LocalScreenOpenedAt`), so when a
  scrolling list rebuilds its first item as you scroll back, that item doesn't grab the cursor.
- **`glow`** is always in place, with no height when not focused. Adding and removing it as
  the cursor moved changed the shape of each card's modifier list, which is slower and can
  disturb focus.
- **`BoomTitle`**: text in the Doom font with the fire gradient and a hard shadow.
- **`GameTile`**: a box-art-style tile: a gradient of the accent colour fading to black, the
  name in `BoomTitle`, and a small badge ("FREE", "LOCKED", "PLAY"). Locked games are drawn
  see-through (`graphicsLayer { alpha }`) until the cursor reaches them.
- **`ColorSwatch`**: a round colour button for Settings. "Game colours" is drawn as a rainbow
  ring (`Brush.sweepGradient`, colours going round a circle).
- **`SmallButton`** has a `selected` look, for the chosen view and for Pin.
- **`SectionLabel`**: spaced-out capitals ("LOAD ORDER"), like a console menu.

### `ui/HomeScreen.kt` (new, replaces `GameListScreen.kt`)
One `LazyColumn` (a list that scrolls to the cursor by itself) with these rows:
1. **Pinned**: a `LazyRow`, a list that scrolls sideways. A tile plays its profile straight away.
2. **Games**, depending on the view:
   - **List**: one `ListCard` per game, as before.
   - **Cards**: a `LazyRow` of big tiles.
   - **Grid**: `BoxWithConstraints` says how wide the screen is, so we fit as many 190 dp
     columns as there's room for. `chunked(3)` splits the games into rows of 3, and empty
     `Spacer`s keep a short last row's tiles the same width.
3. **Import files** and **Settings**, side by side.

Each game is wrapped in `WithAccent(its colour)`. The `contentPadding` on the sideways rows
leaves room for a focused tile to grow and glow without being cut off at the edges.

### `ui/SettingsScreen.kt` (new)
The colour circles, the three view buttons, the sounds switch, the data folder (moved here
from the game list) and an About line with the version and the font credits. The version is
read from Android (`packageManager.getPackageInfo`), so it always matches `build.gradle.kts`.

### `ui/MenuSounds.kt` (new)
Loads the three sounds into a `SoundPool` once. `move()` is skipped for a quarter of a second
after A or B: opening a screen also moves the cursor to its first item, and a tick on top of
the chirp sounded messy. `LocalMenuSounds` hands it to every card.

### `tools/make_sounds.py` (new)
Builds the sounds from sine and square waves, using only Python's standard library, so they're
ours (GPLv3) with no licence questions. Each beep fades in for 3 ms and fades out, so it doesn't
click. The `.wav` files are committed, so building the app doesn't need Python. Change the
numbers and run it again to change a sound.

### `tools/make_icon.py` (new) and the icon files
A font stores each letter as an outline. `fontTools` reads the outlines of "B" and "D" from
New Rocker and writes them as path text ("M10,20 L30,40..."), which is exactly what a vector
drawable's `pathData` wants. The script scales the letters into the icon's safe middle area,
flips them (font units go *up* from the baseline, screen units go *down*), and writes:
- `ic_launcher_foreground.xml`: the letters with the fire gradient over a dark outline;
- `ic_launcher_monochrome.xml`: a plain version for Android 13's themed icons, which tint
  every icon to match the wallpaper.

### `ui/BoomDroidApp.kt` (changed)
- New screens `Home` and `Settings` (the old `Games` screen is now `Home`).
- The header is one line: `BoomTitle` on the left, button help on the right, leaving more
  room for games.
- Each screen about a game is wrapped in that game's accent.
- `AnimatedContent`: changing screen fades the new one in instead of jumping.
- B plays the back sound.
- Pins: `togglePin` saves the change and says so in the status line.

### `ui/GameScreen.kt` (changed)
Each profile row gets a **Pin** button next to Edit (press Right twice). It's outlined while
the profile is pinned, and reads "Unpin".

### `ui/PlayerInput.kt` (new)
Remembers when you last pressed a button (MainActivity tells it about every press), and writes
each press and each cursor move to Android's log under the tag `BoomDroidFocus`. With the
handheld plugged in, `adb logcat -s BoomDroidFocus` shows exactly what moved the cursor and
why, which is how we'd track down a cursor problem on a real device.

### `MainActivity.kt` (changed)
Loads the settings and creates the sounds in `onCreate`, frees the sounds in `onDestroy`,
provides both to the UI, and saves every settings change. Deleting a profile also unpins it.

### `ui/OnboardingScreen.kt` (changed)
The wizard's heading uses `BoomTitle`, and its colours follow the accent.

## How to test it on the Duo

1. Install over the wizard build. The app icon is now "BD" in fiery letters.
2. The home page shows **Cards**. Move left and right: each tile grows, glows and pulses in its
   game's colour, with a tick. Locked games are faded until you reach them.
3. **Settings**: try each colour, then **Game colours** again. Try **List** and **Grid**,
   pressing B to see each one on the home page. Turn the sounds off and on.
4. Open a game, go to a profile, press Right twice to **Pin**. Back on the home page it's in
   **Pinned**: press A and it starts straight away.
5. Delete a pinned profile: it disappears from Pinned too.
