# How to add your games to BoomDroid

BoomDroid comes with **Freedoom** (Phase 1 and Phase 2), free games you can play straight away.
Every other game needs **your own copy** of its files: BoomDroid never includes them. This guide
says which files each game needs and where they go.

The same guide is in the app: **How to add games** on the home page.

## Where things go

When you first start BoomDroid it asks you to pick one folder (on internal storage or an SD
card). Settings shows which folder that is. Inside it are:

```
BoomDroid/
├── iwads/     games: doom2.wad, heretic.wad, or a whole folder like iwads/Blood/
├── mods/      mods: .wad, .pk3, .deh (Doom games), .zip, .grp (Build games)
├── saves/     your saved games (BoomDroid fills this)
├── configs/   engine settings (BoomDroid fills this)
└── art/       your own tile pictures, if you want them (see "Artwork" below)
```

## Two ways to add a game

1. **Copy the files** into `iwads/`. Connect the handheld to a PC over USB, or use a file
   manager app on the handheld. Then go back to BoomDroid: it looks in its folder every time you
   return to it, and the game unlocks. This works for every game.
2. **Import files** on the home page opens Android's file picker. Pick the game's file and
   BoomDroid copies it into `iwads/`. This works for games that are one file (all the Doom games,
   Duke Nukem 3D, Shadow Warrior...), but **not for Blood**, which is a whole folder.

BoomDroid recognises a game by its contents, not just its name, so a renamed file still works.
If a game stays locked, check that you copied the file from the original (DOS) version of the
game: some newer re-releases use different files.

## Doom-engine games

Copy the file into `iwads/` (or use Import files).

| Game | File | Where to find it |
|---|---|---|
| The Ultimate Doom | `doom.wad` | The Ultimate Doom on Steam or GOG (the original DOS version's file) |
| Doom II | `doom2.wad` | Doom II on Steam or GOG (the original DOS version's file) |
| Final Doom: TNT Evilution | `tnt.wad` | Final Doom on Steam or GOG |
| Final Doom: The Plutonia Experiment | `plutonia.wad` | Final Doom on Steam or GOG |
| Heretic | `heretic.wad` | Heretic: Shadow of the Serpent Riders on Steam or GOG |
| Hexen | `hexen.wad` | Hexen: Beyond Heretic on Steam or GOG |

## Build-engine games

Copy **the whole game folder** into `iwads/`, one folder per game, for example `iwads/Duke3D/`.
The whole folder brings the music and the other files the game uses, not just its main file.

| Game | Main file | Folder | Where to find it |
|---|---|---|---|
| Duke Nukem 3D | `DUKE3D.GRP` | `iwads/Duke3D/` | Atomic Edition (GOG) or 20th Anniversary World Tour (Steam) |
| Blood | `BLOOD.RFF` (+ `SOUNDS.RFF`, `GUI.RFF`, `TILES000.ART`...) | `iwads/Blood/` | One Unit Whole Blood or Fresh Supply (GOG or Steam). Folder only: can't be imported as one file |
| Shadow Warrior | `SW.GRP` | `iwads/ShadowWarrior/` | Shadow Warrior Classic (Steam or GOG) |
| Redneck Rampage | `REDNECK.GRP` | `iwads/Redneck/` | Redneck Rampage Collection (GOG or Steam) |
| Redneck Rampage Rides Again | `REDNECK.GRP` | `iwads/RidesAgain/` | Redneck Rampage Collection. **Use its own folder**: both Redneck games' main file is `REDNECK.GRP` |
| PowerSlave / Exhumed | `STUFF.DAT` | `iwads/PowerSlave/` | The original DOS version (called Exhumed in Europe) |
| NAM | `NAM.GRP` | `iwads/NAM/` | |
| WWII GI | `WW2GI.GRP` | `iwads/WW2GI/` | |

### Add-ons

An add-on needs its main game too. Put its file next to the main game's file (in the same
folder), and it appears in the game list.

| Add-on | File | Goes next to |
|---|---|---|
| Duke It Out in D.C. | `DUKEDC.GRP` | `DUKE3D.GRP` (or its own folder in `iwads/`) |
| Duke Caribbean: Life's a Beach | `VACATION.GRP` | `DUKE3D.GRP` (or its own folder in `iwads/`) |
| Duke: Nuclear Winter | `NWINTER.GRP` | `DUKE3D.GRP` (or its own folder in `iwads/`) |
| Blood: Cryptic Passage | `CRYPTIC.INI` and its other files | `BLOOD.RFF` (already there if you copied the whole folder) |
| Shadow Warrior: Wanton Destruction | `WD.GRP` | `SW.GRP` |
| Shadow Warrior: Twin Dragon | `TD.GRP` or `TWINDRAG.GRP` | `SW.GRP` |
| Redneck Rampage: Route 66 | `GAME66.CON` and its other files | `REDNECK.GRP` (Redneck Rampage, not Rides Again) |
| NAPALM | `NAPALM.GRP` | `NAM.GRP` |
| WWII GI: Platoon Leader | `PLATOONL.DAT` | `WW2GI.GRP` |

## Mods

Put mods in `mods/` (or use Import files), then add them to a profile from the game's page:
`.wad`, `.pk3` and `.deh` for the Doom games, `.zip` and `.grp` for the Build games.

## Artwork

Doom-engine games show their own title screen, read from your game file. The Build games'
files don't have one BoomDroid can read, so once you add a free SteamGridDB API key in Settings,
BoomDroid downloads each Build game's artwork from [SteamGridDB](https://www.steamgriddb.com/)
by itself. You can change any game's picture on its page, or put your own in `art/`, named
after the game's main file: `doom2.png`, `DUKE3D.jpg`, `BLOOD.png` (Redneck Rampage Rides Again
uses `RIDESAGAIN.png`).
