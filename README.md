# BoomDroid

An open-source Android launcher for Doom, Doom mods and Build engine games (Duke Nukem 3D, Blood,
Shadow Warrior, PowerSlave and more), built for retro handhelds such as the AYN Thor, AYN Odin and
Retroid Pocket Duo. Controller-first, console-style, with mod support.

BoomDroid ships with no games. You add your own copies of the game files: commercial games
(Doom, Doom II, Final Doom, Duke Nukem 3D, Blood, Quake...) or free ones such as
[Freedoom](https://freedoom.github.io/) and [LibreQuake](https://github.com/lavenderdotpet/LibreQuake),
which BoomDroid recognises (and has box art for) but no longer bundles in the APK.

## Status: fresh start

BoomDroid was restarted from scratch in November 2026 with a smaller scope (Doom first,
Build engine games added in 0.10) and a new "Big Screen" look. The first version's code is still in the
git history before this restart.

| Milestone | What it adds | State |
| --- | --- | --- |
| 0 | Plan and clickable design mock-up | Done |
| 1 | App skeleton: Home and Games tabs, controller focus, fonts, logo | Done |
| 2 | Chocolate Doom, then UZDoom, start Freedoom | Done |
| 3 | Controls in game, in-game menu, touch overlay | Done |
| 4 | Setup wizard, library scan, new logos | Done (PR #14) |
| 5 | Game hubs, profiles and mods | Done (PR #15) |
| 6 | Box art, menu sounds, polish | Done (PR #16) |
| 6b | Profile library: home page of profile cards, wizard, reordering with Y | Done (PRs #17, #20) |
| 7 | Settings, Show Freedoom switch (switch removed in 0.13.1: Freedoom is no longer bundled) | Done (PR #18) |
| 7b | Heretic, Hexen, Strife, Chex Quest (UZDoom); launching profiles from other apps ([how](docs/launching-from-other-apps.md)) | Done (PRs #19, #20) |
| 8 | v0.9 beta release | Done |
| R1-R5 | Build engine games with Raze: engine, game folder import, play and saves, one controller layout, mods and options ([R1](docs/raze-r1-walkthrough.md), [R2](docs/raze-r2-walkthrough.md), [R3](docs/raze-r3-walkthrough.md), [R4](docs/raze-r4-walkthrough.md), [R5](docs/raze-r5-walkthrough.md)) | Done (PR #22) |
| R6 | Bigger logo and text, Licences screen, 0.10.0 beta | Done (PR #22) |
| T0-T4 | In-game console and cheat codes with BoomDroid's own controller keyboard and quick keys; the AYN Thor's bottom screen as a dashboard and keyboard (switch in Settings and the pause menu); Select alone opens the pause menu; bigger logo; 0.11.0 beta ([T0](docs/terminal-t0-walkthrough.md), [T1](docs/terminal-t1-walkthrough.md), [T2](docs/terminal-t2-walkthrough.md), [T3](docs/terminal-t3-walkthrough.md), [T4](docs/terminal-t4-walkthrough.md)) | This branch |

Walkthroughs of what every file does and why: [milestone 1](docs/milestone-1-walkthrough.md),
[milestone 2](docs/milestone-2-walkthrough.md), [milestone 3](docs/milestone-3-walkthrough.md),
[milestone 4](docs/milestone-4-walkthrough.md),
[milestone 5](docs/milestone-5-walkthrough.md), [milestone 6](docs/milestone-6-walkthrough.md).

## Building

You need:

- **A full JDK, version 17 or newer** (the Android Gradle Plugin needs 17+; CI uses Temurin 17,
  and 21 works too). It must be a JDK, not just a Java runtime (JRE), because Gradle needs the
  `javac` compiler. Android Studio's bundled JDK is fine. Check with `javac -version`.
- The Android SDK, with NDK 27.3.13750724 and CMake (Android Studio's SDK Manager installs them).

Open the folder in Android Studio, or from a terminal:

    git submodule update --init --recursive   # fetch the engines' source code (see below)
    ./gradlew testDebugUnitTest               # unit tests, on the computer
    ./gradlew installDebug                    # build and install on a connected handheld

`--recursive` matters: SDL_mixer has submodules of its own (the ogg, vorbis, flac, opus and
mpg123 music codecs), and UZDoom and Raze compile those. Without them their native build fails.

## Licences

BoomDroid is GPLv3 (see LICENSE). The interface font Inter is
under the SIL Open Font License (copies in `app/src/main/assets/licenses`). Chocolate Doom and
SDL_net are GPLv2+, Raze (the Build engine games) is GPLv2 with its Build engine code under the Build licence (free distribution only, so BoomDroid must stay free; `BUILDLIC.TXT` is in `app/src/main/assets/licenses` and in the app under Settings > Licences), UZDoom is GPLv3, OpenAL Soft and libsndfile are LGPL, SDL and SDL_mixer are zlib-licensed. No game data is packed into the APK.
