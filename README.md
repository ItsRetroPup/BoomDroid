# BoomDroid

An open-source Android launcher for Doom-engine games, built for retro handhelds such as the
AYN Thor, AYN Odin and Retroid Pocket Duo. Controller-first, with mod support.

BoomDroid ships with [Freedoom](https://freedoom.github.io/). Commercial games (Doom, Doom II,
Final Doom, Heretic, Hexen) are never included: import your own copies of the game files.

## Status

**Milestone 1: skeleton launcher.** A Compose app with a D-pad navigable game list. No engine yet.
See [the walkthrough](docs/milestone-1-walkthrough.md) for what every file does and why.

| # | Milestone | State |
|---|-----------|-------|
| 1 | Skeleton app (Kotlin + Compose, D-pad list) | done |
| 2 | Native "hello" (NDK, CMake, SDL2) | next |
| 3 | First engine: Chocolate Doom + Freedoom | |
| 4 | Library and WAD import | |
| 5 | Profiles and mod load order | |
| 6 | UZDoom (Doom, Heretic, Hexen, PK3 mods) | |
| 7 | Polish and GitHub release | |

## Building

- Android Studio: open this folder and press Run.
- Command line: `./gradlew assembleDebug` (needs the Android SDK and Java 17+).
- Or download the APK from the latest run in the **Actions** tab.

## License

GPLv3. See [LICENSE](LICENSE). "Doom" is a trademark of id Software; this project is not affiliated with id Software, ZeniMax or Bethesda.
