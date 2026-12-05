# Milestone 2 walkthrough: Chocolate Doom and UZDoom play Freedoom

Part 1 puts a real engine behind the Play button. On the Home tab the two **Classic · Freedoom**
pins now start Chocolate Doom with the bundled Freedoom. The other pins still show a message
(UZDoom is part 2, your own Doom files come with the setup wizard in milestone 4).

## What to try on the Thor

1. Open BoomDroid. The cursor starts on **Classic · Freedoom 1**.
2. Press **A**. "Starting Freedoom 1…" shows, and the game opens (the first time takes about a
   second longer while Freedoom is copied out of the app).
3. Play: **A or RT** fire, **LT** (hold) run, **B** use / open doors, **Y** automap,
   **LB / RB** weapons, **Start** Doom's menu.
4. Quit from Doom's menu (Quit Game, then **Y** or **A**). You're back on the Home tab.
5. Try **Classic · Freedoom 2** the same way.

## How a game starts

```
HomeScreen  A on a pin
└─ rememberPlay (ui/Play.kt)
   ├─ background thread: ChocolateDoom.installBundledIwad   copy freedoom1.wad out of the APK
   │                     ChocolateDoom.arguments             write settings, build the command line
   └─ startActivity(EngineActivity)                          a new screen, in its own process
      └─ SDLActivity (from SDL)  loads libSDL2.so ... libchocolate-doom.so, calls the C main()
```

## The pieces, one by one

### C side (app/src/main/cpp)

- **third_party/**: SDL, SDL_mixer, SDL_net and Chocolate Doom, as git submodules. A submodule
  is another project's repository pinned to one exact commit, so we use their code without
  copying it into ours. Run `git submodule update --init --recursive` once after cloning.
- **CMakeLists.txt**: the recipe CMake follows to compile the C code into `.so` libraries.
  SDL is the layer between C and Android (window, input, sound). SDL_mixer mixes sound,
  SDL_net is the networking Chocolate Doom expects.
- **chocolate-doom/CMakeLists.txt**: Chocolate Doom's own recipe builds desktop *programs*.
  Android can only load a *library* and call its `main()`, so we list the Doom source files
  ourselves and build them as `libchocolate-doom.so`.
- **chocolate-doom/boomdroid_input.c**: two controller tweaks without editing Chocolate Doom's
  code. A linker option (`--wrap`) sends two of its function calls through our code first:
  holding **A** counts as pulling the right trigger (so A fires and still confirms in menus),
  and **Y** answers "yes" to "Are you sure?" questions.

### Kotlin side (engine/)

- **Engine.kt**: the list of engines a profile can pick (Chocolate Doom, UZDoom).
- **EngineActivity.kt**: the game screen. It extends SDL's `SDLActivity`, which does the hard
  work; we only say which libraries to load and which arguments to pass. It runs in a separate
  process, so a crash in C can't take the launcher down, and that process ends when you quit,
  so the next game starts fresh.
- **ChocolateDoom.kt**: copies the IWAD out of the APK (C can't read inside the APK zip),
  writes controller settings the first time only (so your own Options-menu changes are kept),
  and picks the save folder.
- **CommandLine.kt** and **ConfigFile.kt**: plain Kotlin with no Android code, so their unit
  tests run on the computer.

### Where the files go

Until the setup wizard (milestone 4) lets you pick the BoomDroid folder, everything lives in
the app's own folder, `Android/data/io.github.itsretropup.boomdroid/files/`:
`iwads/`, `config/chocolate-doom/` and `saves/chocolate-doom/<game>/`.

### Build changes

- **app/build.gradle.kts**: the NDK version, arm64 only, the CMake recipe, SDL's Java folder,
  and the `prepareFreedoom` task that downloads Freedoom 0.13.0 once, checks its fingerprint,
  and packs the WADs into the APK.
- **AndroidManifest.xml**: the engine screen, its own process, and OpenGL ES 2.0.

## Part 2: UZDoom

The **Modern · Freedoom 1** and **Modern · Freedoom 2** pins start the same Freedoom in UZDoom:
modern renderer, smooth mouse-look on the right stick, and **X** jumps.

- **uzdoom/** is a second Gradle module. Each module can run only one CMake build, and UZDoom's
  big C++ build has to be the top of its own CMake project, so it gets a module of its own. The
  app depends on it, and its `libuzdoom.so` and data files are merged into the APK.
  - **boomdroid.cmake** runs inside UZDoom's build: it adds SDL, OpenAL Soft (3D sound) and the
    music codecs, and switches off desktop-only parts.
  - **host-build.cmake** first builds UZDoom's helper tools *for the Mac* and packs its
    resource files (uzdoom.pk3 and friends). They're tools the build runs, not part of the app.
  - **boomdroid_uzdoom.c** answers a few Linux calls that Android forbids or lacks, using the
    same `--wrap` trick as Chocolate Doom's input tweaks.
- **engine/UzDoom.kt**: copies UZDoom's data files out of the APK, writes the settings it must
  have on Android (OpenGL ES, no touch-as-mouse), sets Linux-style folders (HOME, APPDIR) as
  environment variables, and runs our controller layout once with `-exec`.
- **engine/Ini.kt**: edits UZDoom's .ini settings file, changing only the lines we set.
