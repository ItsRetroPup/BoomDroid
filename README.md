# BoomDroid

An open-source Android launcher for Doom and Doom mods, built for retro handhelds such as the
AYN Thor, AYN Odin and Retroid Pocket Duo. Controller-first, console-style, with mod support.

BoomDroid will ship with [Freedoom](https://freedoom.github.io/). Commercial games (Doom, Doom II,
Final Doom) are never included: you add your own copies of the game files.

## Status: fresh start

BoomDroid was restarted from scratch in November 2026 with a smaller scope (Doom only first,
Build engine games later) and a new "Big Screen" look. The first version's code is still in the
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
| 7 | Settings, Show Freedoom switch | Done (PR #18) |
| 7b | Heretic, Hexen, Strife, Chex Quest (UZDoom); launching profiles from other apps ([how](docs/launching-from-other-apps.md)) | Done (PRs #19, #20) |
| 8 | v0.9 beta release | This branch |

Walkthroughs of what every file does and why: [milestone 1](docs/milestone-1-walkthrough.md),
[milestone 2](docs/milestone-2-walkthrough.md), [milestone 3](docs/milestone-3-walkthrough.md),
[milestone 4](docs/milestone-4-walkthrough.md),
[milestone 5](docs/milestone-5-walkthrough.md), [milestone 6](docs/milestone-6-walkthrough.md).

## Building

Open the folder in Android Studio, or from a terminal:

    git submodule update --init   # fetch the engines' source code (SDL, Chocolate Doom, UZDoom)
    ./gradlew testDebugUnitTest   # unit tests, on the computer
    ./gradlew installDebug        # build and install on a connected handheld

## Licences

BoomDroid is GPLv3 (see LICENSE). The interface font Inter is
under the SIL Open Font License (copies in `app/src/main/assets/licenses`). Chocolate Doom and
SDL_net are GPLv2+, UZDoom is GPLv3, OpenAL Soft and libsndfile are LGPL, SDL and SDL_mixer are zlib-licensed, and Freedoom is BSD-licensed (its
COPYING.txt is packed into the APK next to the WADs).
