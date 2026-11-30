# Raze milestone R1: the engine builds and boots

Goal: Raze 1.11.0 (the Build engine port: Duke Nukem 3D, Blood, Shadow Warrior...) compiles
inside BoomDroid and starts a game on the Thor. Nothing about it is in the app's screens yet:
that is R2 (game list and import) and R3 (profiles). See the plan:
https://claude.ai/artifact/K9VjcrASSUDCEzXSXX5a33

## What was added, and why

| Piece | What it is | Why it's needed |
|---|---|---|
| `third_party/Raze` | Raze's source as a git submodule, pinned to tag 1.11.0 | We compile the engine ourselves: there is no Android build of it we may reuse. A submodule is "a link to another repo at an exact commit", so everyone builds the same code. |
| `:raze` module (`raze/`) | A Gradle module that runs Raze's own CMake build | Each Gradle module can run one C++ build, and Raze's must be the top of its own. Same reason `:uzdoom` exists. |
| `raze/src/main/cpp/boomdroid.cmake` | Our script CMake runs right after Raze's `project()` line | Lets us switch on OpenGL ES, switch off Vulkan, and turn Raze's program into `libraze.so`, without editing Raze's files. |
| `raze/src/main/cpp/host-build.cmake` | Builds helper tools on the computer first | Raze generates code and packs `raze.pk3` (menus, fonts) during the build, using programs that run on your Mac, not on the phone. |
| `raze/src/main/cpp/sdl_joystick.cpp` | Our copy of Raze's controller file | Raze 1.11 reads controllers as a raw joystick, so A, B and the triggers have no names. SDL's "game controller" API names them the Xbox way. |
| `raze/src/main/cpp/boomdroid_raze.c` | `seteuid()` that does nothing | Raze calls it on start; Android kills apps that do. |
| `Engine.RAZE` | A third value in the list of engines | The compiler then points at every `when` that must learn about Raze (`EngineActivity`, `Play`). |
| `EngineActivity` | Loads `libSDL2.so` then `libraze.so` for Raze | SDL starts whichever library is last in the list. |
| `engine/Raze.kt` | Copies `raze.pk3` out of the APK, writes `raze.ini` (where the games are), the controller layout, the command line | Same job `UzDoom.kt` does for UZDoom. |
| `CommandLine.raze` | The words Raze receives: `-iwad Blood/BLOOD.RFF -config ... -savedir ... -exec ...` | Raze finds games in its search folders and starts the one whose path *ends* with that name. |
| `Ini.replaceSection` | Swaps a whole `[Section]` of an .ini | Raze's folder list repeats `Path=` once per folder, which `Ini.merge`'s "one value per name" can't hold. |
| Debug door in `MainActivity` | `adb shell am start -a ...DEBUG_RAZE --es game <file>` | Until R2/R3 there is no way to pick a Build game in the app. It only works in debug builds, and is removed in R3. |

## Try it

    adb shell am start -n io.github.itsretropup.boomdroid/.MainActivity \
      -a io.github.itsretropup.boomdroid.action.DEBUG_RAZE \
      --es game "/storage/emulated/0/BoomDroid/iwads/Duke3d/DUKE3D.GRP"

## Checked by tests

`IniTest` (replaceSection) and `CommandLineTest` (the `-iwad folder/FILE` words) run on a computer.
