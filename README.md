# BoomDroid

An open-source Android launcher for Doom-engine games, built for retro handhelds such as the
AYN Thor, AYN Odin and Retroid Pocket Duo. Controller-first, with mod support.

BoomDroid ships with [Freedoom](https://freedoom.github.io/). Commercial games (Doom, Doom II,
Final Doom, Heretic, Hexen) are never included: import your own copies of the game files.

## Status

**Milestone 2: native hello.** The launcher now starts a C program (built with the NDK, CMake
and SDL2) that fills the screen with a colour; A changes it, B goes back. No Doom engine yet.
Walkthroughs of what every file does and why: [milestone 1](docs/milestone-1-walkthrough.md),
[milestone 2](docs/milestone-2-walkthrough.md).

| # | Milestone | State |
|---|-----------|-------|
| 1 | Skeleton app (Kotlin + Compose, D-pad list) | done |
| 2 | Native "hello" (NDK, CMake, SDL2) | done |
| 3 | First engine: Chocolate Doom + Freedoom | next |
| 4 | Library and WAD import | |
| 5 | Profiles and mod load order | |
| 6 | UZDoom (Doom, Heretic, Hexen, PK3 mods) | |
| 7 | Polish and GitHub release | |

## Building

SDL2 is a git submodule, so clone with `git clone --recurse-submodules`, or run
`git submodule update --init` in an existing clone.

- Android Studio: open this folder and press Run. It offers to install the NDK and CMake if missing.
- Command line: `./gradlew assembleDebug` (needs the Android SDK, NDK 27.3.13750724, CMake 3.22.1 and Java 17+).
- Or download the APK from the latest run in the **Actions** tab.

## License

GPLv3. See [LICENSE](LICENSE). "Doom" is a trademark of id Software; this project is not affiliated with id Software, ZeniMax or Bethesda.

Third-party code: [SDL2](https://libsdl.org) (zlib license, compatible with GPLv3) in `third_party/SDL`.
