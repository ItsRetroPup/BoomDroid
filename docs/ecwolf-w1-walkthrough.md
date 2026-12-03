# Wolfenstein milestone W1: ECWolf builds and boots

Goal: ECWolf 1.4.2 (the Wolfenstein 3D engine port: Wolfenstein 3D, Spear of Destiny, Super 3D
Noah's Ark) compiles inside BoomDroid and starts a game on the Thor. Nothing about it is in the
app's screens yet: that's W2 (game list, import, profiles). Plan:
https://claude.ai/artifact/1UbtuZgqvesM71Aw2z7M8H

## The big idea

ECWolf already knows how to build for Android. But its Android version was a complete app of its
own: a Java launcher, touch controls drawn on top of the game, and a file of "JNI glue" (the
bridge between Java and C) made for that launcher. BoomDroid already has every one of those, so
we keep ECWolf's engine and throw away its app. All of that happens in our own files: nothing
under `third_party/ECWolf` is edited, so moving to a newer ECWolf later is just moving the
submodule.

## What was added, and why

| Piece | What it is | Why it's needed |
|---|---|---|
| `third_party/ECWolf` | ECWolf's source as a git submodule, pinned to tag 1.4.2 | We compile the engine ourselves. A submodule is "a link to another repo at an exact commit", so every build uses the same code. |
| `:ecwolf` module (`ecwolf/build.gradle.kts`) | A Gradle module that runs ECWolf's own CMake build | Each Gradle module runs one C++ build, and ECWolf's has to be the top of its own, like UZDoom's and Raze's. It only builds the `engine` target (`libecwolf.so`). |
| `ecwolf/src/main/cpp/host-build.cmake` | Builds ECWolf's `zipdir` tool on the Mac, then packs `ecwolf.pk3` | `ecwolf.pk3` holds ECWolf's menus, fonts and the definition of every enemy and item. It's packed by a little program that must run on the computer doing the build, not on the phone. |
| `ecwolf/src/main/cpp/boomdroid.cmake` | Our script CMake runs right after ECWolf's `project()` line | Five jobs: use the Mac-built `zipdir`; add SDL2, SDL_mixer and SDL_net exactly as the app builds them; hand those to ECWolf's SDL search so it doesn't build its own older copies; skip ECWolf's `android-libs/` folders (its launcher and touch controls); and swap its three Android files for ours. |
| `ecwolf/src/main/cpp/boomdroid_ecwolf.cpp` | Our Android glue | `SDL_main()` is the function SDL starts the game with: it moves into the folder holding `ecwolf.pk3` and calls ECWolf's real main. The rest are empty stand-ins for things ECWolf's game code still asks its old app for ("draw the touch controls now"). Without them the library wouldn't load. |
| `Engine.ECWOLF` | A fourth value in the list of engines | The compiler then points at every `when` that must learn about it (`EngineActivity`, `ButtonMap`, `QuickKeys`, `Play`). |
| `Engine.hasConsole` | True for UZDoom and Raze only | BoomDroid asks the C code "is the console open?". Before, that was "any engine but Chocolate Doom"; ECWolf has no console, and asking a library that can't answer would crash. |
| `EngineActivity` | Loads `SDL2`, `SDL2_mixer`, `SDL2_net`, then `ecwolf` | SDL starts whichever library is last. ECWolf plays sound through SDL_mixer, like Chocolate Doom. |
| `app/build.gradle.kts` | Keeps one copy of `libSDL2_mixer.so` and `libSDL2_net.so` | The app and the ecwolf module both build them, identically. Two files with one name in an APK is an error unless we say "keep the first". |
| `engine/EcWolf.kt` | Copies `ecwolf.pk3` out of the APK, writes our two settings into `ecwolf.cfg`, builds the command line | The same job `Raze.kt` does for Raze. The settings: `BaseDataPaths` (look for games only in this game's folder) and `ShowIWadPicker = 0` (never ask which game: `--data wl6` already says). |
| `ButtonMap` (ECWOLF) | The approved Wolf3D layout: B opens doors, LT runs | Saved now so the Buttons step works later; ECWolf only receives it in W3. |
| Debug door in `MainActivity` | `adb shell am start -a ...DEBUG_ECWOLF --es folder <folder>` | Until W2 there's no way to pick a Wolfenstein game in the app. Debug builds only, removed in W2. |

## Try it

    adb shell am start -n io.github.itsretropup.boomdroid/.MainActivity \
      -a io.github.itsretropup.boomdroid.action.DEBUG_ECWOLF \
      --es folder "/storage/emulated/0/BoomDroid/iwads/Wolfenstein 3D shareware"

## Results on the Thor (2 Dec 2026)

- Builds on the MacBook; `libecwolf.so` is 1.9 MB and `ecwolf.pk3` 179 KB. The APK is now about 119 MB.
- The shareware (`*.WL1`) starts: title screen, then E1M1 with sound. ECWolf sees the built-in
  pad as "Odin Controller" through SDL's game controller API, so no controller fix like Raze's
  was needed (still to be checked by hand).
- Known look: the title and status bar are 4:3 with black bars at the sides. Widescreen options
  come with the controls and options work in W3.

## Checked by tests

`EcWolfTest` (command line, settings file edits, finding the game by file ending) and
`ButtonMapTest` run on a computer.
