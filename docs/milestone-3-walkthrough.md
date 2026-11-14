# Milestone 3 walkthrough: Chocolate Doom + Freedoom

**Goal:** pick *Freedoom: Phase 1* in the launcher, press A, and play E1M1 with the
handheld's own controls. Phase 2 starts MAP01 the same way.

Milestone 2 proved the plumbing works: Kotlin → SDLActivity → SDL2 → a C `main()`. This
milestone keeps that plumbing exactly as it was and swaps the toy `hello.c` for a real engine.
Most of the new work is getting the engine *built* and getting its *files* in place.

## The big picture

```
 Launcher process                                   ":engine" process
 ────────────────                                   ─────────────────────────────────────
 press A on Freedoom: Phase 1
   │
   ├─ (background thread) copy assets/freedoom/freedoom1.wad
   │     → /data/.../files/iwads/freedoom1.wad         (first time only)
   ├─ write files/chocolate-doom/*.cfg               (first time only)
   └─ startActivity(EngineActivity, args) ─────────► EngineActivity (SDLActivity)
                                                       loads libSDL2, libSDL2_mixer,
                                                       libSDL2_net, libchocolate-doom
                                                       calls main("-iwad", ".../freedoom1.wad",
                                                                  "-config", ..., "-extraconfig", ...)
                                                       ...you play...
                                                       Quit Game → exit(0) → process ends
                                                     ◄─ Android shows the launcher again
```

## New words

- **IWAD**: the main game data file (levels, graphics, sounds, music). Freedoom's are
  `freedoom1.wad` (Doom-style episodes) and `freedoom2.wad` (Doom II-style maps).
- **Static library (`.a`)**: a bundle of compiled code that gets *copied into* a `.so` when
  it's linked. A **shared library (`.so`)** is a separate file loaded at run time. We use
  static libraries for Chocolate Doom's internal parts and shared ones for SDL, so all of
  Chocolate Doom ends up in one `libchocolate-doom.so`.
- **APK assets**: files packed inside the APK that the app can read with Android's
  `AssetManager`. They aren't normal files on disk.
- **Coroutine**: Kotlin's lightweight way to run work in the background and pick up where
  it left off when that work finishes, without callbacks.

## File by file

### `third_party/chocolate-doom`, `third_party/SDL_mixer`, `third_party/SDL_net` (new submodules)
Pinned to Chocolate Doom **3.1.1**, SDL_mixer **2.8.1** and SDL_net **2.2.0**, the latest
releases. Same idea as SDL in milestone 2: the real upstream code, at a fixed version, without
copying it into our history. Chocolate Doom needs SDL_mixer for sound and SDL_net for
multiplayer. After pulling, run `git submodule update --init` again to download the three new ones.

### `app/src/main/cpp/CMakeLists.txt` (changed)
Now builds four libraries instead of two:
- **SDL2**: unchanged.
- **SDL_mixer**: mixes sound effects and music. It can play many music formats, but some need
  libraries we don't have (Opus, MOD, MIDI instrument files, WavPack). Those are switched off.
  WAV, Ogg, FLAC and MP3 stay on because their code is built into SDL_mixer; Chocolate Doom
  can use them for optional "music packs". Doom's own music doesn't need any of them: Chocolate
  Doom plays it through its built-in **OPL** synthesizer, an emulation of the AdLib/Sound Blaster
  chip that PCs had in 1993. That's why you hear authentic-sounding music with no extra files.
- **SDL_net**: networking.
- **Chocolate Doom**: via `add_subdirectory(chocolate-doom)`, our own recipe (next file).
- `CMAKE_POSITION_INDEPENDENT_CODE ON`: static libraries that end up inside a `.so` must be
  compiled as code that works wherever in memory the `.so` gets loaded.

### `app/src/main/cpp/chocolate-doom/CMakeLists.txt` (new)
Our recipe for building Chocolate Doom as a library. **Why not use theirs?** Chocolate Doom's
own `CMakeLists.txt` builds *desktop programs* (chocolate-doom, -heretic, -hexen, -strife,
-setup, -server). Android can't start a program; SDLActivity loads a `.so` and calls its
`main()`. So we:
1. **Write `config.h` ourselves.** On a PC, a "configure" step checks the machine and writes
   `config.h` with the answers ("is there a `strcasecmp` function?"). We fill in Chocolate
   Doom's own template, `cmake/config.h.cin`, with the answers for Android. We leave out the
   optional extras (libsamplerate, libpng, FluidSynth).
2. **Reuse their small recipes** for `textscreen`, `opl`, `pcsound` and `src/doom`, each
   built as a static library.
3. **List the shared engine files** from their `src/CMakeLists.txt` and build them as
   `libchocolate-doom.so`, linked against those static libraries and the SDL libraries.
   Some files are for other systems (`w_file_win32.c`, `i_winmusic.c`). Their code is inside
   `#ifdef _WIN32` blocks, so on Android they compile to nothing. Listing them anyway keeps our
   list identical to upstream's, which makes upgrades easy to check.

`i_main.c` has an ordinary `int main(int argc, char **argv)`. Because it includes `SDL.h`,
it becomes `SDL_main` on Android, exactly like `hello.c` did. We didn't change a single line
of Chocolate Doom.

### `app/build.gradle.kts` (changed)
- **The `prepareFreedoom` task.** Freedoom's two WADs are about 57 MB. Committing that to git
  would make every clone slow forever. Instead, the build:
  1. downloads the official Freedoom 0.13.0 zip once into `.downloads/` (git-ignored, so
     `clean` doesn't throw it away),
  2. checks its **SHA-256** fingerprint. If even one byte differs (a bad download, or someone
     tampering with the file), the build stops instead of shipping it,
  3. unpacks just `freedoom1.wad`, `freedoom2.wad`, `COPYING.txt` and `CREDITS.txt` into
     `build/generated/freedoom-assets/freedoom/`.
  `inputs`/`outputs` tell Gradle when the task can be skipped, and
  `tasks.named("preBuild") { dependsOn(prepareFreedoom) }` makes it run before Android
  collects the assets.
- `assets.srcDir(freedoomAssetsDir)`: adds that folder to the APK's assets.
- **Shared debug key.** `signingConfigs { getByName("debug") { storeFile = file("debug.keystore") ... } }`.
  Android only installs an update over an app signed with the **same key**. Until now, every
  computer and every GitHub build machine made its own random debug key. That's why the Duo
  refused to update without uninstalling first. Now one debug key lives in the repo
  (`app/debug.keystore`, with Android's standard public password `android`), so every debug
  build matches. It's safe to commit because it only signs test builds. Real releases
  (milestone 7) will use a private key that never goes into git. `.gitignore` still blocks all
  other keystores, with one `!app/debug.keystore` exception.
- New dependency `kotlinx-coroutines-android` (version in `libs.versions.toml`).
- `versionName = "0.3.0-m3"`.

### `engine/ChocolateDoom.kt` (new)
Everything the launcher does before the engine can start.
- **`installBundledIwad()`** copies the WAD from the APK's assets to
  `files/iwads/freedoom1.wad`. *Why copy?* Kotlin can read assets through `AssetManager`, but C
  code opens files with plain `fopen()`, which needs a real path on disk.
  - It skips the copy if the file is already there and newer than the app install
    (`lastUpdateTime`), so it only happens on first launch and after an update that might
    bring a newer Freedoom.
  - It writes to `freedoom1.wad.partial` and **renames** at the end. A rename is instant, so if
    the app is killed mid-copy you never get a half-written WAD that would crash the engine.
- **`arguments()`** builds the `argv` list: `-iwad <path> -config <path> -extraconfig <path>`.
  These are Chocolate Doom's normal command-line options, the same ones you'd type on a PC.
- **Default config files.** Chocolate Doom keeps settings in two files: `default.cfg` (the
  original 1993 Doom settings) and `chocolate-doom.cfg` (its own additions). When you quit, it
  saves its full settings back to those files, including anything you changed in its Options
  menu. So we must not overwrite them on every launch. Instead:
  - `DEFAULTS_VERSION` is a number we bump whenever our defaults change. The version last
    applied is stored in a small file, `boomdroid-defaults-version`.
  - On launch, if the stored number is lower (or missing, on a first launch), `mergeSettings()`
    applies our defaults *once*. It keeps every line in the file except the ones we have a
    default for, then adds ours. Your other settings (volume, screen size...) survive.
  - That's why your Duo picks up the new right-trigger layout without reinstalling: the build
    you tested had no version file yet, so the next launch applies version 2.

  What our defaults change:
  - `use_gamepad 1` + `use_joystick 1`: turn the controller on (it's off by default on PC).
  - `joystick_guid "000…"`: Chocolate Doom only looks for a controller if this isn't empty.
    A dummy ID makes it pick the first controller it finds (the built-in one), and it then
    saves the real ID.
  - Button mapping. Chocolate Doom does it in two steps:
    `joyb_fire 0` means fire is *virtual button 0*, and `joystick_physical_button0 22` means
    virtual button 0 is *physical button 22*, the right trigger. Numbers 0 to 20 are SDL's
    buttons. Chocolate Doom adds 21 and 22 for the left and right triggers, because SDL treats
    triggers as analogue axes rather than buttons. The comments in the file list the numbers.

    | Control | In the game | In menus |
    |---|---|---|
    | Left stick | move / strafe | move the cursor |
    | Right stick | turn | |
    | Right trigger or A | fire | confirm / "yes" |
    | Left trigger | run (hold) | |
    | B | use (doors, switches) | back / "no" |
    | Y | automap | |
    | LB / RB | previous / next weapon | |
    | Start | open menu | |
    | X | free | |

    In Chocolate Doom's menus, whatever button *fires* is also the button that *confirms*, and
    whatever button *uses* is also *back*. Chocolate Doom only allows one button per action,
    so on its own it can't have fire on both the trigger and A. `boomdroid_input.c` (below) adds
    that. Use stays on B, so B means "back" everywhere, as in the launcher. X will get an
    inventory button for Heretic and Hexen with UZDoom in milestone 6, which also brings fully
    remappable controls. Apart from A, this is Chocolate Doom's own "modern gamepad" preset,
    which is based on the official Unity port of Doom.
  - `use_analog 1`: smooth stick turning instead of on/off.
  - `use_mouse 0`: on Android a screen touch is also reported as a mouse. Off, so a stray
    touch can't spin you around or fire.
  - `show_endoom 0`: skips the DOS-style text screen shown after quitting, which would need a
    second window.

### `app/src/main/cpp/chocolate-doom/boomdroid_input.c` (new)
Makes **A count as the right trigger** inside Chocolate Doom, so A fires in the game and
confirms in menus, and the trigger still works too.

To read the right trigger, Chocolate Doom asks SDL "how far is it pulled?" by calling
`SDL_GameControllerGetAxis(pad, SDL_CONTROLLER_AXIS_TRIGGERRIGHT)`. We answer that question
ourselves, without editing Chocolate Doom:
- CMake links the library with `-Wl,--wrap=SDL_GameControllerGetAxis`. That's an instruction to
  the **linker** (the tool that joins compiled code into a `.so`): "in this library, send every
  call to `SDL_GameControllerGetAxis` to `__wrap_SDL_GameControllerGetAxis` instead, and let
  `__real_SDL_GameControllerGetAxis` mean the original".
- Our `__wrap_` function says: if the question is about the right trigger and A is held, answer
  "fully pulled" (`SDL_JOYSTICK_AXIS_MAX`). Otherwise, pass the question on to the real SDL.

**Why not just edit Chocolate Doom?** Every change to upstream code has to be redone each time
we upgrade to a new Chocolate Doom version. A wrapper lives in our own repo and keeps working.

I checked this on Linux with a virtual gamepad made by SDL: right trigger reads 0 with nothing
pressed, 32767 with A held, and the left trigger stays at 0 with A held.

### `MainActivity.kt`: the first A press fix (changed)
**The bug:** right after opening the app, the first A press on the game list did nothing and
the second one worked.

**Why (most likely; it only shows on a real device):** Android starts every app in **touch mode**, where no view has Android focus. Compose
had already highlighted the first card, but that's *Compose's* focus, inside our one big Compose
view. Android only delivers button presses to the view that has *Android* focus. So Android used
the first press to move its focus onto our Compose view, and only the second press reached the card.

**The fix:** `dispatchKeyEvent()` runs for every button press before any view sees it. If the
press comes from a controller or keyboard and our Compose view doesn't have Android focus yet, we
call `requestFocusFromTouch()` on it first. That gives it focus and leaves touch mode, which makes
sense because the player is clearly using buttons. Then the press is delivered as normal. So the
very first A press reaches the card.

### `engine/EngineActivity.kt` (changed)
`getLibraries()` is now `SDL2, SDL2_mixer, SDL2_net, chocolate-doom`. A library has to be
loaded after the libraries it uses, so SDL2 comes first and the engine (whose `main()` runs)
comes last. Everything else is unchanged from milestone 2. The `exitProcess` in `onDestroy`
matters more now: Chocolate Doom's quit calls C `exit(0)`, which ends the `:engine` process.
Because the launcher runs in a different process, it keeps running and Android shows it again.

### `MainActivity.kt` (changed)
`launchGame()` is a `suspend` function: it can pause and resume without freezing the screen.
`withContext(Dispatchers.IO) { ... }` runs the WAD copy and config writing on a background
thread meant for file work, then returns to the main thread to call `startActivity`. If we
copied 28 MB on the main thread, the UI would freeze and Android might show "isn't responding".

### `ui/GameListScreen.kt` (changed)
- `onLaunch` is now `suspend (Game) -> Unit`.
- `rememberCoroutineScope()` gives the screen a scope for background work that is cancelled
  automatically if the screen goes away.
- A small `LaunchStatus` (sealed: `Idle`, `Preparing`, `Failed`) drives the status line:
  "Preparing Freedoom: Phase 1..." while copying, or the error if it fails (for example, storage
  is full), instead of crashing. Pressing A again while it's preparing does nothing, so you
  can't start two copies.

### `AndroidManifest.xml` (changed)
`<meta-data android:name="SDL_ENV.SDL_ANDROID_TRAP_BACK_BUTTON" android:value="1" />`.
SDL turns `SDL_ENV.<name>` entries into settings when it starts. Normally Android's Back
gesture would close the engine screen instantly, mid-level, without saving. With this on, Back
goes to the game, which ignores it. Quit from the in-game menu (Start → Quit Game).

### `.gitignore`, `README.md`, `libs.versions.toml` (changed)
`.downloads/` is ignored. The README has the status table, submodule note and third-party
licences. Chocolate Doom is GPLv2 *or later* and Freedoom is BSD-style, both compatible with
our GPLv3. The licence travels inside the APK as `assets/freedoom/COPYING.txt`.

### `hello.c` (deleted)
Its job was to prove the pipeline. Chocolate Doom now proves it far more thoroughly.

## How I checked it before you got it
GitHub's machines build the APK. Before that, I also built the same four libraries on
Linux with the same CMake files and ran Freedoom: Phase 1's built-in demo through Chocolate
Doom as a timed benchmark, using BoomDroid's default config files. It played to the end and
saved the settings back with our values intact. That catches build-recipe and config mistakes
early, but not Android-only problems like controllers, which only your handhelds can test.

## Try it

**One-time step:** uninstall the old BoomDroid before installing this APK. The signing key
changes once more, to the shared one, so this is the last time you need to do that.

Download `boomdroid-debug-apk` from the PR's **Checks** → "Build APK" run. The APK is much
bigger now because it contains both Freedoom WADs.

**Done when**, on the Thor, Odin and Retroid Pocket Duo:
1. *Freedoom: Phase 1* + A shows "Preparing..." briefly (first time), then the title screen
   with music.
2. Start → New Game (A or right trigger) → pick an episode and skill → E1M1 loads.
3. Left stick moves, right stick turns, right trigger and A both fire, B opens the first door,
   left trigger runs, Y shows the automap, LB/RB switch weapons once you have more than one.
4. Start → Quit Game → A (yes): you're back in the launcher, no crash. Launching again works.
5. Open BoomDroid and press A once: the first press starts the game.
6. *Freedoom: Phase 2* starts MAP01.

If something goes wrong:
`adb logcat -s SDL SDL/APP AndroidRuntime DEBUG`. Chocolate Doom's startup messages
(`I_InitGamepad: ...`, `OPL_Init: ...`) show up there too, and `I_InitGamepad` tells you
whether the controller was found.

## Next: milestone 4
The library and import: a file picker to import your own `doom.wad`, `doom2.wad`, Heretic and
Hexen files, detection of which game a WAD is, and a proper game list built from what you own.
Done when a Doom II you imported yourself launches.
