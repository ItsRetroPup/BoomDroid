# Milestone 6 walkthrough: UZDoom

**Goal:** play Heretic and Hexen, and play PK3 gameplay mods at a good frame rate on the Thor,
Odin and Retroid Pocket Duo.

Chocolate Doom (milestone 3) plays Doom like it was in 1993. That's lovely, but it can't run
Heretic or Hexen in BoomDroid, and it can't read **PK3** files, the zip-based format most modern
mods use. **UZDoom** can do both. It's a modern engine descended from ZDoom and GZDoom, with
an OpenGL renderer, scripting, and support for nearly every Doom mod made since the 2000s.

This milestone is mostly *build work*: getting a large C++ program written for PCs to compile
for Android. The Kotlin changes are smaller.

## The big picture

```
 Gradle build
 ├── app module            (as before) SDL2, SDL_mixer, SDL_net, Chocolate Doom
 └── uzdoom module (new)
      1. buildUzdoomHost      builds UZDoom's helper tools + its .pk3 files ON THE PC
      2. prepareUzdoomAssets  copies the .pk3s, soundfont, FM banks into assets/uzdoom/
      3. CMake (Android)      UZDoom's own CMakeLists.txt + our hook boomdroid.cmake
                              → libuzdoom.so (with OpenAL Soft, ZMusic, FluidSynth inside)

 Play ─► launchGame(entry, profile)
           engineFor(game, mod kinds) ── Chocolate Doom ─► ChocolateDoom.arguments(...)
                                    └─── UZDoom ────────► UzDoom.prepare(...)
                                                            copy engine files (first run)
                                                            uzdoom.ini settings
                                                            controller layout (once per game)
                                                            env vars: APPDIR, HOME, XDG_*
           EngineActivity(engine, args, env)
             loads SDL2 + uzdoom  → SDL_main → UZDoom's main()
```

## New words

- **Cross-compiling**: building on one kind of computer (GitHub's Linux PC, x86) for another
  (an ARM Android handheld). The program you build can't run on the machine building it.
- **Host tools**: small programs a build runs *during* the build. UZDoom has three: `re2c` and
  `lemon` turn grammar files into C code for its scripting language, and `zipdir` packs its
  data folders into `.pk3` files. When cross-compiling, these must be built for the PC, not
  the phone, or the build couldn't run them.
- **CMake hook**: a file CMake runs in the middle of someone else's build. It lets us change
  UZDoom's build without editing UZDoom's files.
- **Stand-in (stub)**: a small replacement for a library, giving the same function names with
  a simpler (or empty) inside.
- **Environment variable**: a name=value setting a process carries around, read by C code with
  `getenv()`. Linux sets several (like `HOME`) for every program; Android doesn't.

## Why UZDoom gets its own module

A Gradle module can run exactly one CMake build. The app module's CMake build is ours: it pulls
in SDL and Chocolate Doom. UZDoom's build is huge and expects to be the *top* of its CMake
project (it has its own `project(UZDoom)` and dozens of options). So the new `uzdoom` module
points CMake straight at `third_party/UZDoom/CMakeLists.txt`.

It's an Android **library** module: it builds a `.so` and some assets, and the app module
depends on it (`implementation(project(":uzdoom"))`), which merges both into the APK.

## File by file

### `third_party/UZDoom` and `third_party/openal-soft` (new submodules)
UZDoom at tag 5.0.3 and OpenAL Soft at 1.25.2, pinned like the other submodules. **We never
edit them.** Every change is made from the outside, so updating to a newer UZDoom later is
just moving the submodule.

### `uzdoom/build.gradle.kts` (new)
- `CMAKE_PROJECT_UZDoom_INCLUDE=boomdroid.cmake`: the hook (next section).
- `ANDROID_STL=c++_static`: UZDoom is C++; this puts the C++ standard library inside
  `libuzdoom.so` instead of shipping a separate `libc++_shared.so`.
- `targets += "zdoom"`: build only the game. (UZDoom's game target is still called `zdoom`
  inside its build, from its ZDoom days.)
- Debug builds use `RelWithDebInfo`: optimised, with debug info kept. An unoptimised UZDoom
  runs far too slowly to test with.
- `version = cmakeVersion` (3.31.6): this module needs a newer CMake than the app module's
  3.22.1, because OpenAL Soft's build uses a CMake 3.26 feature. Android Studio offers to
  install it from the SDK Manager the first time; GitHub's build installs both.
- `buildUzdoomHost` runs `host-build.cmake` (below), with the Android SDK's own CMake.
- `prepareUzdoomAssets` copies what UZDoom reads at run time into `assets/uzdoom/`:
  - `uzdoom.pk3`: the engine's own data (menus, fonts, scripts, shaders).
  - `game_support.pk3`, `brightmaps.pk3`, `lights.pk3`, `game_widescreen_gfx.pk3`: fixes and
    extras for each game, glowing textures, dynamic light definitions, widescreen status bars.
  - `soundfonts/uzdoom.sf2`: the instrument samples that MIDI music is played with.
  - Two FM synth banks, for players who choose the OPL/OPN "retro sound card" music in the menu.

### `uzdoom/src/main/cpp/host-build.cmake` (new)
A CMake *script* (run with `cmake -P`), not a build file. It configures UZDoom a first time,
for the PC, and builds only the three host tools and the `.pk3` files. That also writes
`ImportExecutables.cmake`, a list of where the tools are.

UZDoom's build supports exactly this: when cross-compiling, it reads that list
(`IMPORT_EXECUTABLES`) instead of building the tools again.

### `uzdoom/src/main/cpp/boomdroid.cmake` (new): the hook
CMake runs this right after UZDoom's `project(UZDoom)` line. In order:

1. **Host tools.** Sets `FORCE_CROSSCOMPILE` and `IMPORT_EXECUTABLES`. If the tools are missing
   (say Android Studio configured the project before Gradle ran `buildUzdoomHost`), it builds them.
2. **pkg-config.** A tool Linux builds use to find installed libraries. On GitHub's machine
   it would find the PC's libraries and try to put them in an Android app, so we point it at
   an empty folder of ours. The one thing it finds there is our GLib description (below).
3. **Features.** `HAVE_GLES2` on (the OpenGL ES renderer, which every Android GPU has),
   Vulkan off, OpenAL linked in, and `VID_BACKEND=2` so OpenGL ES is the default renderer.
4. **Libraries.**
   - SDL2 is built with the same settings as the app module, so the one `libSDL2.so` in the
     APK works for both engines. Both modules build it, and `pickFirsts` in
     `app/build.gradle.kts` tells Gradle to keep one copy.
   - UZDoom writes `#include <SDL2/SDL.h>`, but SDL's source tree has just `include/SDL.h`. We
     make a folder containing a link named `SDL2` that points at SDL's include folder, so both
     spellings work.
   - OpenAL Soft is built as a static library (it goes inside `libuzdoom.so`), using Android's
     OpenSL ES audio.
   - Setting `SDL2_INCLUDE_DIR`, `OPENAL_LIBRARY` and the others *before* UZDoom asks
     (`find_package(...)`) answers the question in advance. Our libraries are used instead of
     searching the PC.
5. **A library, not a program.** UZDoom's build says `add_executable(zdoom ...)`. An Android
   app can't start programs: Java/Kotlin loads `.so` libraries and calls into them. CMake lets
   you *redefine a command*, so our `add_executable` turns `zdoom` into
   `add_library(zdoom SHARED ...)` and passes everything else to the real one (`_add_executable`).
6. **Finishing touches**, run at the very end with `cmake_language(DEFER ...)`, once the target
   exists. Add our C file, the `seteuid` wrap, Android's `log` library, and `-static-openmp`.
   UZDoom uses OpenMP to spread some work over several CPU cores. By default the NDK links it
   as a separate `libomp.so` that isn't in the APK. The first build on the Duo stopped with
   "libomp.so not found" for exactly that reason. `-static-openmp` puts OpenMP inside
   `libuzdoom.so`.
   - Two small details: UZDoom's own file uses the old `target_link_libraries(zdoom x)` form,
     and CMake doesn't allow mixing that with the `PRIVATE` form on one target, so we use the
     old form too.
   - Our C file is left out of UZDoom's precompiled header, which is C++ only.

**Where's `main()`?** SDL's header `SDL_main.h` does `#define main SDL_main` on Android, and
UZDoom includes `SDL.h` in the file with its `main()`. So UZDoom's `main` quietly becomes the
`SDL_main` that SDLActivity calls. No code change needed.

### `uzdoom/src/main/cpp/boomdroid_uzdoom.c` (new)
The `--wrap` trick again (like A-as-RT in milestone 3). The first thing UZDoom's `main()` does
is `seteuid(getuid())`, a Linux security habit. Android blocks that system call for apps, and
the app would be killed on the spot. `-Wl,--wrap=seteuid` sends the call to our
`__wrap_seteuid`, which does nothing and reports success. We are already a normal unprivileged
app, which is what the call was trying to ensure.

### `uzdoom/src/main/cpp/boomdroid_compat.h` (new)
Android's C library gains functions with each Android version, and we build for Android 8
(API 26), the app's minimum. UZDoom uses one function that only arrived in Android 9:
`fexecve`, which restarts the program after some video settings change. This header is read
before every UZDoom file (the compiler's `-include` option) and renames it to our
`boomdroid_fexecve` in `boomdroid_uzdoom.c`. Ours always fails: an Android app can't replace
its own process, so UZDoom just quits instead of restarting.

### `uzdoom/src/main/cpp/glib-stub/` (new): a GLib stand-in
UZDoom plays MIDI music with **FluidSynth** (inside its ZMusic library). On Linux, FluidSynth
uses **GLib** for threads, locks and a few helpers, and UZDoom's build insists on finding it.
Android has no GLib. Building the real one for Android needs Meson, gettext and libffi, which
is a lot of work for about 40 small functions.

`include/glib.h` provides exactly those names, built on what Android has:
- **Threads** with `pthread_create` / `pthread_join`. A `GThread` is shared by two owners (the
  new thread and whoever started it), so it counts its owners and the last one frees it.
- **Locks** (`GMutex`, `GRecMutex`), **conditions** (`GCond`) and **per-thread values**
  (`GPrivate`) map to their pthread equivalents.
- **Atomic operations** map to the compiler's `__atomic_*` built-ins. "Atomic" means another
  thread can never see a half-changed value.
- File checks (`stat`), a clock that never jumps (`CLOCK_MONOTONIC`), and memory helpers.

Everything is `static inline`, so there's nothing to link. We claim to be GLib 2.56 so
FluidSynth takes the same code paths as on a normal Linux PC. FluidSynth itself ships the same
kind of stand-in for Windows (`win32_glibstubs.h`); ours is the POSIX version.

The `glib-2.0.pc` file that `boomdroid.cmake` writes is how pkg-config "finds" it. It only adds
our include folder.

Before pushing, all 39 FluidSynth source files were compiled against the stand-in on a PC with
both GCC and Clang, with no errors.

### `uzdoom/src/main/cpp/vpx-stub/` (new)
UZDoom can play VP8 video cutscenes (some mods use them) through libvpx, and its build requires
it. Our stand-in answers "I can't decode this" (`VPX_CODEC_INCAPABLE`), and UZDoom then skips
the video. Doom, Heretic and Hexen have no videos, so nothing is lost for now.

### `engine/EngineActivity.kt` (changed)
One screen for both engines. The Intent now carries:
- `ENGINE`: `getLibraries()` returns `SDL2, SDL2_mixer, SDL2_net, chocolate-doom` or `SDL2, uzdoom`.
- `ENGINE_ENV`: extra environment variables as `NAME=value` strings, set with `Os.setenv`
  before `super.onCreate` (where SDL starts the C code), like `TMPDIR` in milestone 4.

### `engine/UzDoom.kt` (new)
The UZDoom twin of `ChocolateDoom.kt`:
- **Engine files.** Copies `assets/uzdoom/` into the app's private storage on first run, and
  again after an app update. C code can't read files inside the APK. A `.installed` stamp file
  is written *last*, so an interrupted copy is redone next time.
- **Settings.** Every launch, `Ini.merge` makes sure these are in `[GlobalSettings]`:
  - `gl_es=true`: ask Android for an OpenGL ES screen. Without it UZDoom asks for desktop
    OpenGL, which Android doesn't have.
  - `vid_preferbackend=2`: the OpenGL ES renderer.
  - `queryiwad=false`: no UZDoom game picker, since BoomDroid already chose.
  - `use_mouse=false`: Android reports touches as a mouse, so ignore them in game.

  These are put back on every launch because UZDoom can't work without them.
- **Controller layout**, the same as Chocolate Doom's:
  - A and RT fire, LT runs, B uses, X jumps, Y and Select open the automap.
  - LB/RB change weapon, Start opens the menu.
  - UZDoom's own defaults do the rest. The sticks move, turn and look, and the D-pad picks
    inventory items (Heretic and Hexen have an inventory).

  These are `bind` console commands, run once with `-exec`. UZDoom keeps separate bindings
  for Doom, Heretic and Hexen, so a small version file per game remembers that it was done.
  Change a binding in UZDoom's menu and it stays changed.
- **Environment.**
  - `APPDIR` is where UZDoom looks for `uzdoom.pk3` and the music files. On Linux that's set
    when UZDoom runs as an "AppImage", which also keeps everything in one folder, like our copy.
  - `HOME` and `XDG_CONFIG_HOME` / `XDG_DATA_HOME` / `XDG_CACHE_HOME` point at folders under
    `configs/uzdoom/home`. Without `HOME`, UZDoom tries to create `/.config` and stops with an error.
- **Saves**: `saves/uzdoom/<game or profile-id>`, separate from Chocolate Doom's (their save
  formats are different).

### `engine/Ini.kt` (new)
A tiny editor for `.ini` text: set some `name=value` lines inside one `[Section]` and leave every
other line exactly as it was. That covers other sections, comments, and the hundreds of
settings UZDoom writes itself. Plain Kotlin, tested by `IniTest`.

### `engine/CommandLine.kt` (changed)
- `uzdoom(...)`:
  - `-iwad`.
  - `-file`, with WADs **and PK3s together** in profile order. One list keeps their order
    between each other too.
  - `-deh` with the patch files in order.
  - `-config`, `-savedir`, and `-exec` when the controls are due.
  - There's no `-dehlump`: UZDoom applies patches inside WADs by itself.
- `engineFor(game, modKinds)` decides which engine runs a launch:
  - Heretic and Hexen always use UZDoom.
  - A Doom game uses Chocolate Doom, unless a mod is a PK3. Only UZDoom can read those, so
    the whole profile moves to UZDoom.

  It's worked out from the mods each time, not stored, so nothing in the database changed and
  there's no migration this milestone.

### `library/Library.kt`, `KnownGame.kt` (changed)
`EntryState.NeedsEngine` is gone: Heretic and Hexen are simply `Ready` once imported.

### UI (changed)
- The Game screen and the profile editor say which engine each profile plays in ("2 mods, in UZDoom").
- Add-a-mod now lists PK3s too. On a Doom profile that's still Chocolate Doom, a PK3 is marked
  "switches this profile to UZDoom", and adding it says so in the status line.

### Tests
- `CommandLineTest`: UZDoom with no mods, PK3/WAD/deh order, the controls file, and the
  engine choice for Doom with WADs, Doom with a PK3, and Heretic/Hexen (6 new).
- `IniTest`: empty file, replacing values and keeping others, leaving other sections alone,
  merging twice changes nothing (4 new).

That's 42 in total. The new ones passed on a PC before pushing.

## How to test it on the Duo

1. Install over milestone 5. Your profiles and files should still be there.
2. **Heretic**: import `heretic.wad` if you haven't. It now says Ready. Play it. The first
   launch takes a few extra seconds while the engine files are copied.
3. Check the controls: RT and A fire, LT runs, B opens doors, Y shows the map, LB/RB change
   weapons, and the D-pad picks inventory items (Left/Right to choose, Down to use).
4. Check music plays (Heretic's MIDI music goes through FluidSynth and the GLib stand-in).
5. **Hexen**: the same.
6. **A PK3 mod**: import a gameplay PK3 for Doom II, make a profile, Add mod. It's marked as
   switching to UZDoom. Play, and check it runs smoothly.
7. A plain Doom II profile with only WADs should still start Chocolate Doom.
