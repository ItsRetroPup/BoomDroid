# Raze walkthrough: the Build engine games

**Goal:** play Duke Nukem 3D, Blood, Shadow Warrior and the other "Build engine" games from
BoomDroid, with the same controller layout as the Doom games, and with mods.

Ken Silverman's **Build engine** (1995) powered a second wave of 90s shooters after Doom.
**Raze** is a modern engine for all of them, made by the same team as GZDoom. Because it's built
on GZDoom's code, porting it works almost exactly like the UZDoom port in milestone 6. If
something here is unclear, the [milestone 6 walkthrough](milestone-6-walkthrough.md) explains the
same idea in more detail.

No game data is included. You copy your own game folders (from GOG or Steam) into `iwads/`.

## The big picture

```
 Gradle build
 ├── app module       Chocolate Doom (as before)
 ├── uzdoom module    UZDoom (as before)
 └── raze module (new)
      1. buildRazeHost      builds Raze's helper tools + raze.pk3 ON THE PC
      2. prepareRazeAssets  copies raze.pk3 and raze.sf2 into assets/raze/
      3. CMake (Android)    Raze's own CMakeLists.txt + our hook boomdroid.cmake
                            → libraze.so (with OpenAL Soft and ZMusic inside)

 Scan / import ─► WadInspector.inspect(file)
                    BuildGames.identify(file)  size + CRC32 ─► KnownGame.BLOOD, DUKE3D...

 Play ─► launchGame(entry, profile)
           engineFor(Build game) = Raze ─► Raze.prepare(...)
                                            copy raze.pk3 + soundfont (first run)
                                            raze.ini: settings + search folders
                                            controller layout (every launch)
           EngineActivity(RAZE, args, env)
             loads SDL2 + raze → SDL_main → Raze's main()
```

## New words

- **GRP ("group file")**: the Build games' version of a WAD: one file holding many others.
  It starts with the text `KenSilverman`. Duke's is `DUKE3D.GRP`, Shadow Warrior's `SW.GRP`.
- **RFF**: Blood's own archive format (`BLOOD.RFF`, `SOUNDS.RFF`, `GUI.RFF`). Blood also keeps its
  pictures in loose `TILES000.ART`... files, which is why Blood is a *folder*, not one file.
- **CRC32**: a 32-bit fingerprint of a file's contents. Two different files almost never share
  one, so "this size and this CRC32" names an exact release of a game.

## Native build

### `third_party/Raze` (new submodule, Raze 1.11.0)

Raze's source, unchanged, pinned to its latest release.

### `raze/build.gradle.kts`

A copy of the uzdoom module's build file with the names changed. Three jobs:

1. `buildRazeHost` runs `host-build.cmake` on the build PC first.
2. `prepareRazeAssets` copies `raze.pk3` (Raze's menus, fonts and scripts) and `raze.sf2` (a
   General MIDI soundfont, for music) into the APK's assets.
3. The CMake build of `libraze.so`, pointed straight at Raze's `CMakeLists.txt`, with our hook
   file `boomdroid.cmake` run right after Raze's `project()` line.

### `raze/src/main/cpp/host-build.cmake`

Raze's build uses three programs it compiles itself (lemon, re2c, zipdir). Compiled for
Android, they couldn't run on the build PC, so we build them for the PC first. We then run
zipdir ourselves to pack `raze.pk3`: Raze's own pk3 step also copies the file next to the
finished game, which would mean compiling the whole game for the PC too.

### `raze/src/main/cpp/boomdroid.cmake`

The same steps as UZDoom's hook (OpenGL ES, no Vulkan, SDL2 shared, OpenAL Soft static, the
sound file readers, the libvpx stand-in, a library instead of a program). Two things are new:

- **ZMusic.** UZDoom keeps its music library inside its own source, but Raze expects one
  installed on the PC. We build *UZDoom's* copy and answer Raze's `find_package(ZMusic)` with
  it. Why reuse it rather than add another copy? One copy in the repo, and it's a version we
  already know runs on Android. Before relying on it, I built all of Raze for Linux against it:
  every ZMusic function Raze calls is still there, and it compiled and linked cleanly.
- **One miniz.** miniz (a tiny zip library) comes with ZMusic *and* with Raze, the same version.
  CMake refuses two libraries with one name, so we skip Raze's copy. We do it by replacing the
  `add_subdirectory` command with our own *macro* that passes everything through except
  `libraries/miniz`. Why a macro and not a function? A function gets its own "scope" for
  variables, and some of Raze's folders hand settings back with `PARENT_SCOPE`, which would then
  land in our function and be lost. A macro is pasted in place, so there's no extra scope.

The shared files (the GLib and libvpx stand-ins, `audio-codecs.cmake`) are used from the uzdoom
module's folder rather than copied.

### `raze/src/main/cpp/boomdroid_raze.c`

Raze's `main()` calls `seteuid()`, which Android kills apps for. `--wrap=seteuid` sends that call
to our version, which just says "done". Same fix as UZDoom.

### `raze/src/main/cpp/sdl_joystick.cpp`: reading controllers properly

The first test on the Duo showed the player looking up and drifting with nothing pressed, and
none of our buttons worked. The reason: Raze 1.11 reads controllers with SDL's *raw joystick*
functions, which only know "axis 5" or "button 1", numbered however the device likes.

- On Android a trigger at rest reads -1 (fully one way), not 0. Raze's default layout uses
  axis 5, which on the Duo is the left trigger, for looking up and down. So it always "looked up".
- Names like `pad_a` and `ltrigger`, which our layout uses, are only made by Raze's *Windows*
  controller code. On Linux and Android, buttons arrive as `joy1`, `joy2`..., so our layout
  never applied.

SDL's *game controller* functions fix both: every controller is described the Xbox way (left
stick, right stick, triggers resting at 0, A/B/X/Y...). UZDoom, which is newer, already reads
controllers that way. So `sdl_joystick.cpp` is a copy of Raze's file with that added, and
`boomdroid.cmake` builds it instead of Raze's own (`list(TRANSFORM ... REPLACE ...)` swaps the
file name in the list of files to compile). Every change in it is marked `BoomDroid`.

### Touching the screen fired

SDL turns every touch into a pretend mouse click as well, and Raze's mouse button 1 fires.
`Raze.kt` sets `SDL_TOUCH_MOUSE_EVENTS=0`: SDL reads its settings ("hints") from environment
variables too, and this one switches the pretend mouse off.

## Recognising the games

### `library/BuildGames.kt` (new)

Decides whether a file is a Build game's main file, and which game. Not by name alone, because:

- **Names are shared**: Redneck Rampage and Rides Again are *both* `REDNECK.GRP`.
- **Names vary**: Twin Dragon is `TD.GRP` in one shop and `TWINDRAG.GRP` in another.

So we copy what Raze does: a table of every release's exact **size** and **CRC32**, taken from
Raze's own `grpinfo.txt`. The size check is free (no reading), so only files whose size matches
are read to work out a CRC32. A main file whose release isn't in the table (a newer re-release,
say) still counts by its usual name, like `BLOOD.RFF`. Raze double-checks it when it starts.

Two add-ons are not their own file but extra files *in the main game's folder*: Blood: Cryptic
Passage (`CRYPTIC.INI`) and Redneck Rampage: Route 66 (`GAME66.CON`). They count only when the
main game's file sits next to them.

### `library/KnownGame.kt`

- `Engine.RAZE`, and `GameFamily` (`DOOM`, `BUILD`) for the list headings.
- 18 Build games and add-ons. `addon = true` hides an add-on from the list until you have it,
  so the list isn't full of locked expansions.
- `needsFolder`: Blood and the two in-folder add-ons can't be imported as one file.

### `library/WadInspector.kt`, `FolderPaths.kt`, `Importer.kt`

- `inspect` asks `BuildGames` first. A `.grp` that isn't a game is a Build mod (`FileKind.GRP`).
- During an import the file is a temporary copy called `import.partial`, so `inspect` now also
  takes the *picked* file's name.
- The folder scan also looks at `.grp`, `.rff` and the few other main-file names, anywhere.
  `.grp` mods count only inside `mods/`: game folders hold other `.grp` files that belong to the
  game.
- Picking `BLOOD.RFF` in the file picker gives a message to copy the whole folder instead.

## Launching

### `engine/Raze.kt` (new)

The twin of `UzDoom.kt`. Before each launch it:

1. Copies `raze.pk3` and `raze.sf2` out of the APK (only after an install or update).
2. Writes `configs/raze/raze.ini`: the same must-have settings as UZDoom (OpenGL ES, no game
   picker...), and three lists of folders. `GameSearch.Directories` lists *every* Build game's
   folder, because an add-on like Duke It Out in D.C. also needs Duke Nukem 3D's files.
3. Applies the controller layout with `-exec` on every launch (see below).

### `engine/Ini.kt`: `replaceSection`

Raze's folder lists repeat one name (`Path=`) once per folder. `Ini.merge` assumes each name
appears once, so `replaceSection` writes a whole section at once instead.

### `engine/CommandLine.kt`: `raze(...)`

- `-iwad Blood/BLOOD.RFF`: the folder and file name, not the whole path. Raze finds the games
  itself, then picks the one whose path *ends* with this, so the folder name is what tells the two
  `REDNECK.GRP`s apart. (A whole path wouldn't match: Raze adds a `/` in front before comparing.)
- `-cryptic` / `-route66` for the two in-folder add-ons: Raze's own switches for them.
- `-file` with the profile's `.zip`/`.pk3`/`.grp` mods in load order. `canLoad` keeps Doom WADs
  out of Duke profiles (and Build files out of Doom ones), and the add-mod screen uses it too.

## Controls

The same layout as the Doom games, in Raze's command names:

| Button | Action | Raze command |
|---|---|---|
| A, RT | fire | `+Fire` |
| LT | run | `+Run` |
| B | use / open | `+Open` |
| X | jump | `+Jump` |
| Y, Select | automap | `togglemap` |
| LB / RB | previous / next weapon | `weapprev` / `weapnext` |
| Start | menu | `menu_main` |

Raze's own defaults do the rest: sticks move and look, the D-pad picks and uses inventory items
(medkit, jetpack, night vision...), and clicking the left stick crouches.

### Blood is different

Blood's weapons have an alt-fire, so Blood gets its own changes on top (`Raze.controlsFor`):

| Button | Blood action | Raze command |
|---|---|---|
| LT | jump | `+Jump` |
| RB | alt-fire | `+Alt_Fire` |
| LB | next weapon | `weapnext` |
| X | run | `+Run` |

### Applied every launch

At first the layout was applied once per game, like UZDoom's. On the Duo, fire then stopped
working in Duke the second time. Raze saves its bindings only when it shuts down properly, and
an Android app is often just stopped instead, so the layout was never saved and Raze's own
defaults came back (whose fire button uses a UZDoom command name Raze doesn't have). Now
`Raze.kt` passes the layout with `-exec` on every launch. The cost: a change made in Raze's
controls menu only lasts until the game closes.

### Tilt was a joystick

SDL offers a device's tilt sensor (accelerometer) as a pretend joystick, and Raze used it like a
controller: holding the Duo tilted read as "walk backwards". `SDL_ACCELEROMETER_AS_JOYSTICK=0`
switches that off.

## Touch controls (no controller)

Without a controller (on a phone, say), a see-through game pad is drawn over the game:
touch anywhere on the left half for a move stick, on the right half for a look stick, plus
A/B/X/Y, the shoulders and triggers, Start/Select and a small D-pad. Under each button is a
word saying what it does in that game (`TouchLabels.kt`).

How it works, in three files:

- `org/libsdl/app/TouchPadJoystickHandler.java`: SDL asks its Java side for the list of
  controllers. Ours answers with the real ones *plus a made-up one*, "BoomDroid touch
  controls". It has to live in SDL's own package to build on SDL's class, and because that
  class is private to the package, ours must be too. `TouchPad.java` next to it is a small
  public class that our Kotlin code calls instead (Kotlin can't reach into a private class).
- `engine/TouchControls.kt`: an Android `View` that draws the pad and turns each touch into a
  button press or stick movement *of that made-up controller*.
- `engine/EngineActivity.kt`: puts both in place, but only when no real controller is
  connected, and hides the pad if one is plugged in mid-game.

Why pretend to be a controller instead of sending keys? Every engine already has a controller
layout (Blood's included), so the touch pad follows it with no engine changes, in all three
engines. The Duo's and Thor's built-in buttons count as a controller, so there you won't see
the touch pad.

## UI

- The game list now has a heading per family: **Doom**, then **Build**, in all three views.
- Each Build game has its own accent colour, starting from the colours Raze uses for it.
- A locked Blood says "Copy your Blood folder into iwads/" instead of offering the file picker.

## Tests

`BuildGamesTest` (new) makes empty files of the right *size* (they take no disk space) and gives
`identify` a pretend CRC, so it can check the Redneck pair, renamed add-ons, unknown releases,
the in-folder add-ons and imports without any real game files. `RazeCommandLineTest` checks the
command line; `IniTest` checks `replaceSection`.
