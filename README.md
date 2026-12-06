# BoomDroid

BoomDroid is a free, open-source Android launcher for classic first-person shooters, made for
retro handhelds such as the AYN Thor, AYN Odin and Retroid Pocket Duo. It plays Doom and its
cousins, the Build engine games (Duke Nukem 3D, Blood, Shadow Warrior...), Wolfenstein 3D and
Quake, all from one console-style library you drive with the controller.

BoomDroid ships with no games. You bring your own game files (from the original discs, Steam or
GOG, or free games such as Freedoom), and BoomDroid recognises them, gives each a card with box
art, and starts it in the right engine with your mods.

**Latest release:** [0.13.1-beta.1](https://github.com/ItsRetroPup/BoomDroid/releases/tag/v0.13.1-beta.1)
(pre-release). arm64 handhelds with Android 10 or newer. It has only been tested on the AYN Thor
so far.

## What it does

- **One library for four engine families.** BoomDroid includes five engines and picks the
  right one for each game:
  [UZDoom](https://github.com/UZDoom/UZDoom) and [Chocolate Doom](https://www.chocolate-doom.org/)
  for the Doom engine games, [Raze](https://github.com/ZDoom/Raze) for the Build engine games,
  [ECWolf](https://maniacsvault.net/ecwolf/) for Wolfenstein 3D and
  [vkQuake](https://github.com/Novum/vkQuake) for Quake.
- **Games are recognised by what's inside them, not their file names.** A renamed `doom2.wad`
  still works, and Steam and GOG folders can be added whole.
- **Profiles.** A profile is a game, an engine and a set of mods, with its own button mapping
  and saves. The home screen is a library of profile cards that you can reorder.
- **Mods.** Each game has its own folder of mods. Pick and order them per profile. Quake
  mods (such as Arcane Dimensions) are picked one at a time, with an optional start map.
- **Built for handhelds.** Everything works with the controller. Press Select in a game to open
  BoomDroid's pause menu, which has a console with an on-screen keyboard and quick keys for
  common commands and cheats. On the AYN Thor, the bottom screen can show a dashboard and
  keyboard while you play.
- **Launch from other apps.** Front-ends can start a BoomDroid profile directly
  ([how](docs/launching-from-other-apps.md)).

## Compatible games

You need your own copy of each game. A first-run setup wizard asks where your BoomDroid folder
goes. Put game files in its `iwads/` folder (or import them in the app), and mods in `mods/`.

### Doom engine games (UZDoom, Chocolate Doom)

BoomDroid reads a WAD's contents to tell these games apart, so any release works: the
original DOS versions, Steam, GOG and the 2024 re-release.

| Game | Usual file (IWAD) | Engines |
| --- | --- | --- |
| Doom (shareware, registered and The Ultimate Doom) | `doom.wad` (shareware: `doom1.wad`) | UZDoom, Chocolate Doom |
| Doom II: Hell on Earth | `doom2.wad` | UZDoom, Chocolate Doom |
| Final Doom: TNT: Evilution | `tnt.wad` | UZDoom, Chocolate Doom |
| Final Doom: The Plutonia Experiment | `plutonia.wad` | UZDoom, Chocolate Doom |
| Heretic | `heretic.wad` | UZDoom |
| Hexen | `hexen.wad` | UZDoom |
| Strife (original and Veteran Edition) | `strife1.wad` | UZDoom |
| Chex Quest (1 and 3) | `chex.wad`, `chex3.wad` | UZDoom |
| [Freedoom](https://freedoom.github.io/) Phase 1 and Phase 2 (free) | `freedoom1.wad`, `freedoom2.wad` | UZDoom, Chocolate Doom |

Mods: `.wad`, `.pk3`, `.pk7`, `.zip`, and DeHackEd patches (`.deh`, `.bex`). PK3 and other
UZDoom-only mods are flagged when a profile uses Chocolate Doom.

### Build engine games (Raze)

Add the whole game folder. BoomDroid checks the main file's size and CRC32 against Raze's own
list of releases, so Steam, GOG, Atomic, World Tour and shareware versions are all recognised.
Add-ons are listed when their main game is there too.

| Game | Main file |
| --- | --- |
| Duke Nukem 3D (1.3D, Atomic, World Tour, shareware) | `DUKE3D.GRP` |
| ↳ Duke It Out in D.C. | `DUKEDC.GRP` |
| ↳ Duke Caribbean: Life's a Beach | `VACATION.GRP` |
| ↳ Duke: Nuclear Winter | `NWINTER.GRP` |
| Blood (1.0, 1.1, One Unit Whole Blood) | `BLOOD.RFF` |
| ↳ Blood: Cryptic Passage | `CRYPTIC.INI` or `cryptic.zip` beside Blood |
| Shadow Warrior (including shareware) | `SW.GRP` |
| ↳ Wanton Destruction | `WT.GRP` |
| ↳ Twin Dragon | `TD.GRP` |
| Redneck Rampage | `REDNECK.GRP` |
| ↳ Redneck Rampage: Route 66 | `GAME66.CON` beside Redneck Rampage |
| Redneck Rampage Rides Again | `REDNECK.GRP` (told apart by its contents) |
| PowerSlave / Exhumed | `STUFF.DAT` |
| NAM | `NAM.GRP` |
| Napalm | `NAPALM.GRP` |
| WWII GI | `WW2GI.GRP` |
| ↳ Platoon Leader | `PLATOONL.DAT` |

Mods: `.grp`, `.zip`, `.pk3`, `.pk7`, `.con` and `.def` files. User maps (`.map`) are offered
as "Start on this map".

### Wolfenstein 3D engine games (ECWolf)

Each game is a set of files that share one file extension. BoomDroid looks for `VSWAP` with
`GAMEMAPS` beside it.

| Game | Files |
| --- | --- |
| Wolfenstein 3D | `*.WL6` |
| Wolfenstein 3D shareware | `*.WL1` |
| Spear of Destiny | `*.SOD` |
| ↳ Spear: Return to Danger (mission 2) | `*.SD2` |
| ↳ Spear: Ultimate Challenge (mission 3) | `*.SD3` |
| Spear of Destiny demo | `*.SDM` |
| Super 3D Noah's Ark | `*.N3D` |

Mods: `.wad`, `.pk3`, `.pk7` and `.zip`.

### Quake (vkQuake)

Add the Quake folder, the one that holds `id1/`. Each game is identified by which folder its
`pak0.pak` is in.

| Game | Folder |
| --- | --- |
| Quake (all four episodes) | `id1/` with `pak0.pak` and `pak1.pak` |
| Quake (2021 Enhanced edition) | `rerelease/id1/` (with `QuakeEX.kpf` beside it) |
| Quake shareware | `id1/` with only `pak0.pak` |
| ↳ Scourge of Armagon (mission pack 1) | `hipnotic/` |
| ↳ Dissolution of Eternity (mission pack 2) | `rogue/` |
| ↳ Dimension of the Past (2021 edition only) | `rerelease/dopa/` |
| ↳ Dimension of the Machine (2021 edition only) | `rerelease/mg1/` |
| [LibreQuake](https://github.com/lavenderdotpet/LibreQuake) (free) | `id1/` from a LibreQuake release |

The mission packs need the full Quake, not the shareware. Mods are folders beside `id1/` (for
example `ad/` for Arcane Dimensions) that hold PAK or PK3 files, game code or maps.

Freedoom and LibreQuake are free, and BoomDroid has box art for them, but since 0.13.1 they are
no longer bundled in the APK. Download them from their own sites and add them like any other
game.

## Status and history

BoomDroid was restarted from scratch in November 2026 with a smaller scope and a new
"Big Screen" look. The first version's code is still in the git history before the restart.

| Milestone | What it added | Version |
| --- | --- | --- |
| 0-3 | Plan and design mock-up; app skeleton; Chocolate Doom and UZDoom; controls, in-game menu, touch overlay | |
| 4-6b | Setup wizard and library scan; game hubs, profiles and mods; box art and menu sounds; profile library ([walkthrough](docs/profile-library-walkthrough.md)) | |
| 7-7b | Settings; Heretic, Hexen, Strife and Chex Quest; launching from other apps | |
| 8 | First beta | 0.9.0-beta.1 |
| R1-R6 | Build engine games with Raze, bigger logo and text, Licences screen ([R1](docs/raze-r1-walkthrough.md), [R2](docs/raze-r2-walkthrough.md), [R3](docs/raze-r3-walkthrough.md), [R4](docs/raze-r4-walkthrough.md), [R5](docs/raze-r5-walkthrough.md)) | 0.10.0-beta.1 |
| T0-T4, F1 | Console with controller keyboard and quick keys; AYN Thor bottom screen; Select opens the pause menu; per-profile button mapping ([T0](docs/terminal-t0-walkthrough.md), [T1](docs/terminal-t1-walkthrough.md), [T2](docs/terminal-t2-walkthrough.md), [T3](docs/terminal-t3-walkthrough.md), [T4](docs/terminal-t4-walkthrough.md), [F1](docs/terminal-f1-walkthrough.md)) | 0.11.0-beta.1 |
| W1-W3 | Wolfenstein 3D engine games with ECWolf ([W1](docs/ecwolf-w1-walkthrough.md), [W2](docs/ecwolf-w2-walkthrough.md), [W3](docs/ecwolf-w3-walkthrough.md)) | 0.12.0-beta.1 |
| Q1-Q5 | Quake with vkQuake ([Q1](docs/vkquake-q1-walkthrough.md), [Q2-Q5](docs/vkquake-q2-q5-walkthrough.md)) | 0.13.0-beta.1 |
| | No games bundled in the APK ([walkthrough](docs/no-bundled-games-walkthrough.md)) | 0.13.1-beta.1 |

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

BoomDroid is GPLv3 (see LICENSE). The interface font Inter is under the SIL Open Font License
(copies in `app/src/main/assets/licenses`).

- UZDoom: GPLv3. Chocolate Doom: GPLv2 or later.
- Raze: GPLv2, with its Build engine code under the Build licence (free distribution only, so
  BoomDroid must stay free). `BUILDLIC.TXT` is in `app/src/main/assets/licenses` and in the app
  under Settings > Licences.
- ECWolf: GPLv2 or later (its newer ZDoom-derived parts are BSD-3-clause).
- vkQuake: GPLv2 or later.
- SDL and SDL_mixer: zlib. SDL_net: GPLv2 or later. OpenAL Soft and libsndfile: LGPL.

The full list is in `app/src/main/assets/licenses/NOTICES.txt`. No game data is packed into the
APK. Doom, Duke Nukem 3D, Blood, Wolfenstein 3D, Quake and the other commercial games belong to
their publishers.
