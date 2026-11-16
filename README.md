# BoomDroid

An open-source Android launcher for Doom-engine and Build-engine games, built for retro
handhelds such as the AYN Thor, AYN Odin and Retroid Pocket Duo. Controller-first, with mod support.

BoomDroid ships with [Freedoom](https://freedoom.github.io/). Commercial games (Doom, Doom II,
Final Doom, Heretic, Hexen, Duke Nukem 3D, Blood, Shadow Warrior...) are never included:
import your own copies of the game files. **[How to add your games](docs/importing-games.md)**
says which files each game needs and where they go (the app has the same guide).

## Status

**UI polish.** Freedoom: Phase 1 and Phase 2 are playable out of the box. Import your
own Doom, Doom II, Final Doom, Heretic or Hexen game files to play them too. Doom games run in
[Chocolate Doom](https://www.chocolate-doom.org/), and Heretic, Hexen and anything with a PK3 mod
run in [UZDoom](https://github.com/UZDoom/UZDoom). Make profiles for a game: pick mods (WADs,
PK3s, .deh patches), put them in the order they should load, and play.

On first launch a wizard asks where to keep everything: one BoomDroid folder (internal storage
or an SD card) with `iwads`, `mods`, `saves` and `configs` inside. BoomDroid adds any games and
mods it finds in that folder, including ones you copy there over USB.

**Build engine games** (Duke Nukem 3D, Blood, Shadow Warrior, Redneck Rampage, PowerSlave/Exhumed,
NAM, WWII GI and their official add-ons) run in [Raze](https://github.com/ZDoom/Raze). Copy each
game's folder from your GOG or Steam install into `iwads/`, for example `iwads/Blood/`, and
BoomDroid finds it. Duke Nukem 3D and Shadow Warrior can also be imported as single files
(`DUKE3D.GRP`, `SW.GRP`). Build mods (`.zip` and `.grp`) go in `mods/`.

The home page shows pinned profiles (one press to play) and your games as a list, console-style
cards or a grid, each game in its own accent colour and with its own title screen as artwork
(read from your game files). With your own free SteamGridDB API key, the Build games (whose
title screens BoomDroid can't read) get artwork from SteamGridDB automatically, and you can pick
other artwork for any game. Or put your own pictures in `art/`. Each profile can choose its engine. Settings change the colours, the view and
the menu sounds. The logo and headings use New Rocker and everything else Barlow, both under the
SIL Open Font License.

Walkthroughs of what every file does and why: [milestone 1](docs/milestone-1-walkthrough.md),
[milestone 2](docs/milestone-2-walkthrough.md), [milestone 3](docs/milestone-3-walkthrough.md),
[milestone 4](docs/milestone-4-walkthrough.md), [milestone 5](docs/milestone-5-walkthrough.md),
[milestone 6](docs/milestone-6-walkthrough.md), [data folder wizard](docs/onboarding-walkthrough.md),
[UI polish](docs/ui-polish-walkthrough.md), [Raze and the Build games](docs/raze-walkthrough.md),
[artwork and the games guide](docs/artwork-guide-walkthrough.md).

| # | Milestone | State |
|---|-----------|-------|
| 1 | Skeleton app (Kotlin + Compose, D-pad list) | done |
| 2 | Native "hello" (NDK, CMake, SDL2) | done |
| 3 | First engine: Chocolate Doom + Freedoom | done |
| 4 | Library and WAD import | done |
| 5 | Profiles and mod load order | done |
| 6 | UZDoom (Doom, Heretic, Hexen, PK3 mods) | done |
| 7a | Onboarding wizard: one data folder | done |
| 7b | UI polish: fonts, colours, views, pins, sounds, icon | done |
| 8 | Raze: Duke Nukem 3D, Blood, Shadow Warrior and the other Build games | done |
| 8b | Build game artwork, "How to add games" guide | in progress |
| 7c | v0.9 beta on GitHub releases | on hold |

## Building

SDL2, SDL_mixer, SDL_net, Chocolate Doom, UZDoom, Raze, OpenAL Soft and libsndfile are git submodules, so clone with `git clone --recurse-submodules`, or run
`git submodule update --init` in an existing clone.

- Android Studio: open this folder and press Run. It offers to install the NDK and CMake if missing.
- Command line: `./gradlew assembleDebug` (needs the Android SDK, NDK 27.3.13750724, CMake 3.22.1 and 3.31.6, Java 17+, and a C/C++ compiler for UZDoom's and Raze's build tools).
- The first build downloads Freedoom 0.13.0 (about 60 MB) into `.downloads/`.
- Unit tests: `./gradlew testDebugUnitTest` (runs on your computer, no phone needed).
- Or download the APK from the latest run in the **Actions** tab.

## License

GPLv3. See [LICENSE](LICENSE). "Doom" is a trademark of id Software; this project is not affiliated with id Software, ZeniMax or Bethesda, nor with the owners of the Build engine games.

Third-party code and data, all compatible with GPLv3:
- [SDL2](https://libsdl.org), [SDL_mixer](https://github.com/libsdl-org/SDL_mixer), [SDL_net](https://github.com/libsdl-org/SDL_net) (zlib license) in `third_party/`.
- [Chocolate Doom](https://github.com/chocolate-doom/chocolate-doom) (GPLv2 or later) in `third_party/chocolate-doom`.
- [Freedoom](https://freedoom.github.io/) game data (BSD-style license), downloaded at build time and shipped in the APK.
