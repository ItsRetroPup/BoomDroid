# BoomDroid

An open-source Android launcher for Doom-engine games, built for retro handhelds such as the
AYN Thor, AYN Odin and Retroid Pocket Duo. Controller-first, with mod support.

BoomDroid ships with [Freedoom](https://freedoom.github.io/). Commercial games (Doom, Doom II,
Final Doom, Heretic, Hexen) are never included: import your own copies of the game files.

## Status

**Milestone 5: profiles and mod load order.** Freedoom: Phase 1 and Phase 2 are playable with
[Chocolate Doom](https://www.chocolate-doom.org/) and the built-in controller. Import your own
Doom, Doom II, TNT: Evilution or The Plutonia Experiment IWAD and it becomes playable too.
Make profiles for a game: pick mods (PWADs and .deh patches), put them in the order they should
load, and play. PK3 mods arrive with UZDoom in milestone 6.
Walkthroughs of what every file does and why: [milestone 1](docs/milestone-1-walkthrough.md),
[milestone 2](docs/milestone-2-walkthrough.md), [milestone 3](docs/milestone-3-walkthrough.md),
[milestone 4](docs/milestone-4-walkthrough.md), [milestone 5](docs/milestone-5-walkthrough.md).

| # | Milestone | State |
|---|-----------|-------|
| 1 | Skeleton app (Kotlin + Compose, D-pad list) | done |
| 2 | Native "hello" (NDK, CMake, SDL2) | done |
| 3 | First engine: Chocolate Doom + Freedoom | done |
| 4 | Library and WAD import | done |
| 5 | Profiles and mod load order | done |
| 6 | UZDoom (Doom, Heretic, Hexen, PK3 mods) | next |
| 7 | Polish and GitHub release | |

## Building

SDL2, SDL_mixer, SDL_net and Chocolate Doom are git submodules, so clone with `git clone --recurse-submodules`, or run
`git submodule update --init` in an existing clone.

- Android Studio: open this folder and press Run. It offers to install the NDK and CMake if missing.
- Command line: `./gradlew assembleDebug` (needs the Android SDK, NDK 27.3.13750724, CMake 3.22.1 and Java 17+).
- The first build downloads Freedoom 0.13.0 (about 60 MB) into `.downloads/`.
- Unit tests: `./gradlew testDebugUnitTest` (runs on your computer, no phone needed).
- Or download the APK from the latest run in the **Actions** tab.

## License

GPLv3. See [LICENSE](LICENSE). "Doom" is a trademark of id Software; this project is not affiliated with id Software, ZeniMax or Bethesda.

Third-party code and data, all compatible with GPLv3:
- [SDL2](https://libsdl.org), [SDL_mixer](https://github.com/libsdl-org/SDL_mixer), [SDL_net](https://github.com/libsdl-org/SDL_net) (zlib license) in `third_party/`.
- [Chocolate Doom](https://github.com/chocolate-doom/chocolate-doom) (GPLv2 or later) in `third_party/chocolate-doom`.
- [Freedoom](https://freedoom.github.io/) game data (BSD-style license), downloaded at build time and shipped in the APK.
