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
- **Second fix, after round 2:** the cursor no longer wandered, but at launch nothing was
  highlighted at all. Two levels of focus are involved: Android gives focus to one *view* (our
  whole Compose screen is a single view), and Compose focuses one item inside it. If the view
  doesn't have Android's focus, nothing is highlighted. So the first item now makes sure the
  view has focus first (`requestFocusFromTouch`), keeps trying for three seconds instead of
  one (a cold start can be slow), and the home page keeps its scrolling lists at the start
  until you press something, so the first tile is built and on screen to take the cursor.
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
why, which is how we'd track down a cursor problem on a real device. On the Duo those lines
never showed up in the system log, so it also writes them to a file in BoomDroid's private
folder, started fresh at each launch. For a debug build, read it with
`adb shell run-as io.github.itsretropup.boomdroid cat files/focus-log.txt`.

### `MainActivity.kt` (changed)
Loads the settings and creates the sounds in `onCreate`, frees the sounds in `onDestroy`,
provides both to the UI, and saves every settings change. Deleting a profile also unpins it.

### `ui/OnboardingScreen.kt` (changed)
The wizard's heading uses `BoomTitle`, and its colours follow the accent.

## Round 2: artwork and an engine per profile

After trying the first build, Alex asked for game artwork on the tiles, and for each profile
to choose its engine.

### Where the artwork comes from, and why

Official box art belongs to the games' publishers, and BoomDroid is shared publicly under the
GPL, so we can't ship it in the app. But every game file already contains its own title
screen, and you own that file. So BoomDroid reads the picture straight out of your IWAD:
Doom II shows the Doom II title screen, Heretic shows Heretic's, and Freedoom (free to
share) shows its own. Nothing is copied into the app or the repository.

If you'd rather have box art, or a picture for a profile, put your own in the data folder's
`art/` folder:
- named after the game's file for a game: `doom2.png`, `tnt.jpg`, `heretic.webp`;
- named after a profile for that profile's pinned tile: `Brutal Doom.png`.

### `library/TitleArt.kt` (new)
Plain Kotlin, tested by `TitleArtTest` (5 tests, using tiny WADs built in memory). Checked
against the real Freedoom WADs too.
- **PLAYPAL** is the palette: 256 colours, 3 bytes each. Pictures store one byte per pixel,
  a position in the palette.
- **TITLEPIC** (Doom) is in Doom's picture format: the image is stored as *columns*, each a
  list of "posts" (a starting row, a length, then that many pixels). That's how sprites have
  see-through gaps. `decodePatch` walks the columns and paints the pixels.
- **TITLE** (Heretic, Hexen) is simpler: 320 x 200 bytes, row by row.
- `Reader` is "give me these bytes from the file". With it, the same code reads a file on
  disk or a file packed inside the APK (Freedoom).
- Every number from the file is checked before it's trusted, so a damaged WAD gives "no
  picture", not a crash.

### `library/ArtLoader.kt` (new)
Finds a tile's picture: your own in `art/`, else the title screen, else none. Two caches:
- decoded title screens are saved as PNGs in the app's cache folder, so each WAD is only
  decoded once;
- an `LruCache` keeps the 32 most recently shown pictures in memory, so scrolling is smooth.

Doom's 320 x 200 screens were shown on 4:3 monitors, so the pixels were slightly tall. The
picture is stretched to 640 x 480 with filtering off: the right shape, with crisp pixels.

Large photos you add are loaded at a reduced size (`inSampleSize`), so a 4000-pixel image
doesn't use 60 MB of memory.

### `ui/Artwork.kt` (new)
`rememberArt(entry, profile)` gives a tile its picture. `produceState` starts with what's
already in memory and loads the rest in the background, redrawing the tile when it arrives.
When BoomDroid comes back to the front and `art/` has changed, the pictures load again.

### `ui/Components.kt` (changed again)
`GameTile` draws the picture filling the tile (`ContentScale.Crop`: cover the tile, cut off
what sticks out), with a "scrim" (a see-through dark gradient) at the bottom so the name stays
readable. `ListCard` shows a small thumbnail on the left.

### Engine per profile
- `Profile.engine` (new column): the engine you chose, or null for **Automatic**.
- **Database version 3.** Adding a column to a table on phones that already have one needs a
  migration: `MIGRATION_2_3` runs `ALTER TABLE profiles ADD COLUMN engine TEXT` once.
  Existing profiles get null, so they stay Automatic. `ProfileSchemaTest` checks that the
  version 2 table plus that column is exactly what Room expects for version 3.
- `CommandLine.compatibleEngines(game, mods)`: which engines can play this game with these
  mods. Doom games with WADs: Chocolate Doom or UZDoom. Heretic, Hexen, or any profile with
  a PK3: UZDoom only.
- `CommandLine.engineFor(game, mods, chosen)`: your choice if it can play them, otherwise the
  best one. If you choose Chocolate Doom and then add a PK3, the profile plays in UZDoom (and
  says why) until the PK3 is removed, then goes back to your choice. 4 new tests in
  `CommandLineTest`.
- `ProfileScreen`: an **Engine** row: [Automatic] [Chocolate Doom] [UZDoom], showing only
  the engines that fit, with a line about what each one is like.

## Round 3: artwork from SteamGridDB

Alex asked to fetch artwork from [SteamGridDB](https://www.steamgriddb.com), the community
artwork site that Daijishō, ES-DE and Steam Rom Manager use. It has pictures for Doom,
Heretic and Hexen, and for many Doom mods and megawads (Brutal Doom, Sigil...), which suits
pinned profiles.

**Why each player brings their own API key:** an API key is a password for programs. It tells
SteamGridDB who is asking, so they can limit misuse. If BoomDroid shipped one shared key in
its public source code, anyone could copy it, and one misbehaving copy could get it blocked
for everyone. A free account and a key take a minute to make.

**Where the key is kept:** in a small file in Android's "no backup" folder. Android backs up
most app settings to your Google account, but never that folder, so the key stays on the
handheld. It's only ever sent to SteamGridDB.

### `library/SteamGridDb.kt` (new)
- `search(term)`: `/search/autocomplete/<term>` finds games and mods by name.
- `pictures(game, kind)`: `/grids/game/<id>` for box-art-style pictures (wide or tall, chosen
  by size), or `/heroes/game/<id>` for wide banners. The filters ask for still pictures only
  (PNG and JPEG) and nothing marked adult or flashing.
- `download(url)`: fetches a picture. Pictures are public, so no key is sent with these.
- The key goes in an `Authorization: Bearer <key>` header, the standard way to send one.
- Answers are JSON: `{"success": true, "data": [...]}`. `parseGames` and `parsePictures` read
  them with `org.json`, which Android has built in. `SteamGridDbTest` (4 tests) checks them
  with sample answers. On a PC, Android's copy is only an empty stand-in, so the tests add the
  real library (`testImplementation(libs.org.json)` in `build.gradle.kts`).
- Errors become messages for the player: a rejected key says to check it in Settings, and no
  connection says so.

### `library/SteamGridKey.kt` (new)
Loads and saves the key in `noBackupFilesDir`, and shows it as `••••1a2b`.

### `ui/ChooseArtScreen.kt` (new)
Opened with **Artwork** on a game's page or in a profile's editor:
1. It searches straight away for the game's name, or the profile's name (so a "Brutal Doom"
   profile finds Brutal Doom). **Search** lets you type something else.
2. Pick a result, then a shape: **Wide** (best for BoomDroid's tiles), **Box** or **Banner**.
3. Press A on a picture. It's downloaded and saved as `art/doom2.png` or `art/Brutal Doom.png`,
   exactly like a picture you copied there yourself, so it keeps working offline.
4. **Use the title screen instead** removes your picture again.

B on the pictures goes back to the results. `Fetch` (loading, failed or loaded) is a small
sealed interface, so the screen always knows which of the three to show. Network work runs on
`Dispatchers.IO` inside `LaunchedEffect`, which cancels an old search when you start a new one.

### `ui/Artwork.kt` (changed)
`rememberWebPicture(url)` downloads a preview in the background and keeps the last 60 in
memory, so moving around the picker doesn't download them again.

### `ui/TextEntry.kt` (new)
The profile editor's rename box, now shared: it's also the search box and the key box.

### `library/ArtLoader.kt` (changed)
`save` writes a downloaded picture (to a `.partial` name first, then renames it), replacing
any picture of yours with that name. `remove` deletes it. `fileName` swaps characters that file
systems don't allow (`/ \ : * ? " < > |`) for `_`, so any profile name works.

### Wizard, Settings, manifest
- The wizard's last screen has an optional **Artwork from SteamGridDB** step to enter the key.
- Settings has a **SteamGridDB** row to add, change or remove it.
- `INTERNET` permission in the manifest: BoomDroid only goes online when you open the picker.

## How to test it on the Duo

1. Install over the wizard build. The app icon is now "BD" in fiery letters.
2. The home page shows **Cards**. Move left and right: each tile grows, glows and pulses in its
   game's colour, with a tick. Locked games are faded until you reach them.
3. **Settings**: try each colour, then **Game colours** again. Try **List** and **Grid**,
   pressing B to see each one on the home page. Turn the sounds off and on.
4. Open a game, go to a profile, press Right twice to **Pin**. Back on the home page it's in
   **Pinned**: press A and it starts straight away.
5. Delete a pinned profile: it disappears from Pinned too.
6. Tiles show each game's title screen (Freedoom straight away; your games once imported).
   Copy a picture to `BoomDroid/art/doom2.png`, come back to BoomDroid: Doom II's tile uses it.
7. Open a Doom II profile: under **Engine**, pick UZDoom and play, then Chocolate Doom. A
   Heretic profile only offers Automatic and UZDoom.
8. Settings, SteamGridDB: enter your key (make one at steamgriddb.com/profile/preferences/api).
   Open Doom II, **Artwork**, pick DOOM II, then a Wide picture. The tile changes.
9. In a profile (say Brutal Doom), **Artwork**: search finds the mod by the profile's name. Pin
   the profile to see its picture on the home page.

## Fixes from testing on the Duo

### Typed text was lost when backing out (TextEntry.kt)

The text box (profile name, SteamGridDB key, artwork search) only handed back what you typed
when you pressed the keyboard's Done key. Pressing B closed it and threw the text away. Now
it saves however you leave it:

- **Done or Enter**: saves, as before.
- **B**: a `BackHandler` inside the box catches Back while the box is open, saves, and closes
  the box (instead of leaving the screen). Android's own rule is that the first B closes the
  on-screen keyboard, so with the keyboard up it's B twice.
- **Moving off it with the D-pad**: `onFocusChanged` notices the box lost the cursor.
- **The screen closing**: `DisposableEffect`'s `onDispose` runs when the box disappears.

The last two only save if you changed something, so passing through doesn't count. A
`finished` flag makes sure we only save once, because several of these can happen together
(Done closes the keyboard, which can move the cursor). `rememberUpdatedState` is there because
the Back and dispose code runs later than it's written, and must see the newest text.

### Brutal Doom had music but no sound effects (audio-codecs.cmake)

UZDoom reads Doom's original sound format itself, but hands everything else (WAV, OGG, FLAC,
MP3) to two libraries, libsndfile and mpg123, which it expects to find installed on the
computer. Android doesn't have them, so those sounds were silently skipped. Brutal Doom's
effects are WAV and OGG; its music is MIDI, which UZDoom plays itself.

The new `uzdoom/src/main/cpp/audio-codecs.cmake` compiles them into the app:

- **libsndfile 1.2.2** (new submodule, `third_party/libsndfile`, LGPL) reads WAV, OGG Vorbis,
  FLAC and Opus.
- It needs the Xiph libraries **Ogg, Vorbis, FLAC and Opus**, and UZDoom wants **mpg123**
  for MP3. SDL_mixer already keeps copies of all five in `third_party/SDL_mixer/external`, so
  we reuse those.
- Each library's build asks for the others with `find_package(...)`, which normally searches
  the computer. `FetchContent_Declare(... OVERRIDE_FIND_PACKAGE)` answers "it's this folder",
  so they find each other, and UZDoom's music library (ZMusic) finds them too.
- `DYN_SNDFILE OFF` and `DYN_MPG123 OFF` tell ZMusic to link them in rather than look for
  them at run time.
- A few small adapters: ZMusic expects a target named `mpg123` and a variable spelled
  `SNDFILE_FOUND`, and libsndfile writes `#include <opus/opus.h>`, which needs a folder link
  (the same trick as SDL2's headers).

It was checked on a PC first: a small test program wrote and read back an OGG, FLAC, WAV
and Opus file through the same build setup.

### The cursor started on a game, then jumped to the first pin (MainActivity.kt)

The focus log from the Duo showed the home page first drawn with no pins, so the first game
took the cursor; about 300 ms later the profiles arrived from the database and the cursor
moved to the first pin. The database lists start as `null` ("not loaded yet") instead of
empty lists, and the launcher waits until both have arrived, so it's drawn once, with its pins.
