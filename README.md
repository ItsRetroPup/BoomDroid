# BoomDroid

BoomDroid is a free, open-source Android launcher for classic 1990s shooters, made for retro
handhelds with built-in controllers. It looks and works like a games console dashboard: every
way you like to play a game is a **profile**, shown as a card with box art on the home screen,
and you drive the whole thing with the controller.

Under the hood it runs six well-known open-source engines, compiled into the app:

| Engine | Plays |
| --- | --- |
| **Chocolate Doom** | Doom, Doom II and Final Doom exactly as they played in 1993 |
| **Crispy Doom** | The same three games in widescreen, with a sharper picture and smooth motion |
| **UZDoom** | The whole Doom family with a modern renderer, plus Heretic, Hexen, Strife and Chex Quest, and big gameplay mods |
| **Raze** | The Build engine games: Duke Nukem 3D, Blood, Shadow Warrior, Redneck Rampage, PowerSlave and more |
| **ECWolf** | Wolfenstein 3D, Spear of Destiny and Super 3D Noah's Ark |
| **vkQuake** | Quake and its mission packs, drawn with Vulkan |

**BoomDroid includes no games.** You add your own copies of the game files (from Steam, GOG, old
CDs...) or free games such as [Freedoom](https://freedoom.github.io/) and
[LibreQuake](https://github.com/lavenderdotpet/LibreQuake). A future setup step will offer the
free games and official shareware as optional downloads.

Status: **beta**. It is tested on the **AYN Thor**. Other Android 10+ arm64 handhelds (Retroid
Pocket, AYN Odin...) should work but haven't been tested yet.

## What it does

- **Profile library.** Each profile picks a game, an engine (where there's a choice), mods,
  options, buttons, box art and a name. Two profiles of the same game, say "Doom II classic" and
  "Doom II with Brutal Doom", are two cards. A game you add gets a plain profile
  by itself, so it can be played straight away. Press Y on a card to move it.
- **Mods.** All mods go in one shared folder, `mods/`, and each one shows up in every game of the
  family it suits: a single copy of a weapons mod works in Doom, Doom II and Freedoom. (Folders per
  game from older versions, `mods/doom2/` and so on, still work.) BoomDroid checks each mod and greys
  out the ones the chosen engine can't load, for example PK3 files in Chocolate Doom or Crispy Doom. Quake mods are game folders (like Arcane Dimensions), picked one at a time,
  with an optional start map.
- **Controller first.** Sensible button layouts per game family, which you can change for each
  profile. Select opens BoomDroid's own pause menu in any game: quick save, load a save, the
  console, touch controls, and quit. An on-screen keyboard you drive with the controller
  types console commands and cheats.
- **Games screen.** Every game BoomDroid plays in one list (Select on Home, or the Games button):
  import the games you own, or download the free ones (Freedoom, LibreQuake, Hacx) and the
  official shareware (Doom, Duke Nukem 3D, Wolfenstein 3D, Quake) with one button. Downloads
  are checked against a known fingerprint (SHA-256) before anything is added.
- **AYN Thor second screen.** On the Thor, the bottom screen shows a live map of the level
  (Doom, Build and Wolfenstein games), kills, items, secrets and time, weapon buttons with each
  weapon's own picture, and a keyboard when you type. In the Doom games it wears the game's own
  colours and border art from your files (Settings > Second screen > Style). Switch it on or off
  in Settings or the pause menu. On one-screen devices the stats show in the pause menu.
- **Box art.** Use your own image, or add a free [SteamGridDB](https://www.steamgriddb.com/)
  API key and pick covers from inside the app. Without either, a card shows the game's name.
- **One BoomDroid folder.** The setup wizard asks where it lives (internal storage, SD card or
  any folder; you can move it later in Settings). Games, mods, saves, settings and art all live
  there, and files you import from elsewhere are copied in. Saves and launch shortcuts can each
  go in a folder of your own instead (Settings), for save syncing or a frontend's game folder.
- **Launch from other apps.** Frontends such as ES-DE or Daijishō can start a profile directly
  ([how](docs/launching-from-other-apps.md)).

## Compatible games

BoomDroid recognises games by what's inside the files, not by their names, so a renamed file
still works. Everything below comes from the detection code in
[`KnownGame.kt`](app/src/main/java/io/github/itsretropup/boomdroid/library/KnownGame.kt) and the
files next to it.

### Doom family (single IWAD files)

| Game | Usual file | Engines |
| --- | --- | --- |
| Doom (shareware, registered, The Ultimate Doom, and the 2024 re-release) | `doom.wad` / `doom1.wad` | Chocolate Doom, Crispy Doom, UZDoom |
| Doom II: Hell on Earth | `doom2.wad` | Chocolate Doom, Crispy Doom, UZDoom |
| Final Doom: TNT: Evilution | `tnt.wad` | Chocolate Doom, Crispy Doom, UZDoom |
| Final Doom: The Plutonia Experiment | `plutonia.wad` | Chocolate Doom, Crispy Doom, UZDoom |
| Freedoom: Phase 1 (free) | `freedoom1.wad` | Chocolate Doom, Crispy Doom, UZDoom |
| Freedoom: Phase 2 (free) | `freedoom2.wad` | Chocolate Doom, Crispy Doom, UZDoom |
| Heretic | `heretic.wad` | UZDoom |
| Hexen | `hexen.wad` | UZDoom |
| Strife (original and Veteran Edition; `voices.wad` is picked up when it's beside it) | `strife1.wad` | UZDoom |
| Chex Quest (1 and 3) | `chex.wad` | UZDoom |

Doom mods: `.wad`, `.pk3`, `.pk7`, `.zip`, and DeHackEd patches (`.deh`, `.bex`). Chocolate Doom
and Crispy Doom load only classic WADs and DeHackEd patches; UZDoom loads all of them.

### Build engine games (whole game folders, played in Raze)

Raze checks the exact release of each main file (its size and CRC32), and BoomDroid uses the same
list. Add-ons appear only when their main game is there too, because they need its files.

| Game | Main file | Add-ons BoomDroid lists |
| --- | --- | --- |
| Duke Nukem 3D (1.3D, Atomic, World Tour, Plutonium Pak, shareware) | `DUKE3D.GRP` | Duke It Out in D.C. (`DUKEDC.GRP`), Duke Caribbean: Life's a Beach (`VACATION.GRP`), Duke: Nuclear Winter (`NWINTER.GRP`) |
| Blood (1.0, 1.1, One Unit Whole Blood) | `BLOOD.RFF` | Cryptic Passage (`CRYPTIC.INI` or `cryptic.zip` beside it) |
| Shadow Warrior (incl. shareware and Classic Complete) | `SW.GRP` | Wanton Destruction (`WT.GRP`), Twin Dragon (`TD.GRP`) |
| Redneck Rampage | `REDNECK.GRP` | Route 66 (`GAME66.CON`) |
| Redneck Rampage Rides Again | `REDNECK.GRP` | |
| PowerSlave / Exhumed | `STUFF.DAT` | |
| NAM | `NAM.GRP` | |
| Napalm | `NAPALM.GRP` | |
| WWII GI | `WW2GI.GRP` | Platoon Leader (`PLATOONL.DAT`) |

Build mods: `.grp`, `.zip`, `.pk3`, `.pk7`, `.con`, `.def`, and single user maps (`.map`, offered
as "Start on this map"). A user map belongs to one game, so put it in that game's own folder
(`mods/duke3d/`, `mods/blood/`...), which is also where importing one puts it. Steam and GOG folders
work as they are: BoomDroid finds the game files inside them and copies only those.

### Wolfenstein 3D engine games (folders, played in ECWolf)

Each of these is a set of files that share one ending. BoomDroid needs the `VSWAP` and `GAMEMAPS`
files to be together, plus the rest of the set.

| Game | Files end in |
| --- | --- |
| Wolfenstein 3D | `.WL6` |
| Wolfenstein 3D shareware (episode 1) | `.WL1` |
| Spear of Destiny | `.SOD` |
| Spear of Destiny mission 2: Return to Danger (needs Spear of Destiny) | `.SD2` |
| Spear of Destiny mission 3: Ultimate Challenge (needs Spear of Destiny) | `.SD3` |
| Spear of Destiny demo | `.SDM` |
| Super 3D Noah's Ark | `.N3D` |

Wolfenstein mods: `.pk3`, `.zip`, `.pk7` and `.wad`.

### Quake (folders, played in vkQuake)

Add the whole Quake folder (the one with `id1/` in it). BoomDroid finds each game by its
`pak0.pak`.

| Game | Folder |
| --- | --- |
| Quake (original, all four episodes) | `id1/` with `pak0.pak` and `pak1.pak` |
| Quake (2021 Enhanced edition) | `rerelease/id1/` (with `QuakeEX.kpf` beside it) |
| Quake shareware (episode 1) | `id1/` with only `pak0.pak` |
| LibreQuake (free) | `id1/` from a LibreQuake release |
| Scourge of Armagon (mission pack 1) | `hipnotic/` |
| Dissolution of Eternity (mission pack 2) | `rogue/` |
| Dimension of the Past (2021 edition only) | `dopa/` |
| Dimension of the Machine (2021 edition only) | `mg1/` |

Mission packs need the full Quake beside them (not the shareware or LibreQuake). Quake mods are
any other game folder beside `id1/` that holds `.pak`/`.pk3` files, `progs.dat` or a `maps/`
folder. The shareware can't load mods; that is a rule of the shareware itself.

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

A debug build can't be installed over a signed release from the Releases page (Android refuses
an app signed with a different key). Uninstall the release first; your BoomDroid folder with
games, mods and saves is kept.

## Licences

BoomDroid is GPLv3 (see LICENSE) and is never sold. The engines keep their own licences:
Chocolate Doom, Crispy Doom and SDL_net are GPLv2+, UZDoom is GPLv3, ECWolf is built as its GPL edition
(GPLv2+), vkQuake is GPLv2+, and Raze is GPLv2 with its Build engine code under the Build licence
(free distribution only, which is why BoomDroid must stay free; `BUILDLIC.TXT` is in
`app/src/main/assets/licenses` and in the app under Settings > Licences). OpenAL Soft and
libsndfile are LGPL, SDL and SDL_mixer are zlib-licensed, and the Inter font is under the SIL Open
Font License. Full notices are in `app/src/main/assets/licenses/NOTICES.txt`. No game data is
packed into the APK.
