# Wolfenstein milestone W2: games, import and profiles

Goal: Wolfenstein games show up in BoomDroid like every other game. You can add a game folder,
pick it in the profile wizard's Game step under a "Wolfenstein" heading, and play it with the
profile's own saves. The W1 debug door is gone. Plan: https://claude.ai/artifact/1UbtuZgqvesM71Aw2z7M8H

## The big idea

A Doom game is one file (DOOM2.WAD). A Wolfenstein game is a set of eight files that share one
ending: `VSWAP.WL6`, `GAMEMAPS.WL6`, and so on. The ending says which game it is, and ECWolf's
`--data wl6` option picks the game the same way. So BoomDroid recognises a Wolfenstein game by its
`VSWAP.<ending>` file, and only when `GAMEMAPS.<ending>` (the levels) sits beside it, so a stray
file isn't mistaken for a game.

## What was added, and why

| Piece | What it is | Why it's needed |
|---|---|---|
| `KnownGame` entries | Wolfenstein 3D, its shareware, Spear of Destiny, its two mission packs, the Spear demo, Super 3D Noah's Ark | Each game BoomDroid knows is one entry: its name, the file it's recognised by, a folder name for saves, and which engine plays it (`ECWOLF`). |
| `GameFamily.WOLF` | The "Wolfenstein" heading | The Game step groups games by family. `family` is now worked out from the engine: Raze games are Build, ECWolf games are Wolfenstein, the rest Doom. |
| `requires` for the Spear missions | `SPEAR_RETURN` and `SPEAR_ULTIMATE` need `SPEAR` | The mission packs reuse Spear of Destiny's files, so they only show when Spear is in the same folder. Same idea as Raze's add-ons. |
| `library/WolfGames.kt` | Recognises the games | Plain Kotlin with no Android code, so tests run on a computer. `identify()` is the "VSWAP with GAMEMAPS beside it" rule; `dataExtension()` turns `VSWAP.WL6` into `wl6` for ECWolf. |
| `Library.findWolfGames` | Looks in `iwads/` and its folders, up to 4 deep | Games come in folders (and Steam nests them), so we walk down like the Build scan does. If one game turns up twice, the copy nearest the top wins. |
| `GameFolders` | "+ Add a game folder" now knows Wolfenstein files | When you pick a folder, BoomDroid copies it into `iwads/` if it holds a game it knows. VSWAP files now count. |
| `ProfileEditor` | No Engine step for Wolfenstein (or Build) | Only Doom has a choice of engine. Wolfenstein always uses ECWolf, so asking would be a wasted step. |
| `Play.kt` | Starts ECWolf for a Wolfenstein profile | Passes the game folder, the `--data` ending, the profile's saves folder and its mods to `EcWolf.prepare`. |
| Card colours, SteamGridDB names | Wolf blue, Spear red, Noah green | The colours Alex approved for the name cards (shown when there's no box art), and the names to search SteamGridDB for. |
| `MainActivity` | Debug door removed | The app can now start Wolfenstein itself. |

## Checked by tests

`WolfGamesTest` (recognition, stray files, capitals, subfolders, mission packs need Spear, nearest
copy wins), `GameFoldersTest.steamWolfensteinKeepsBase`, and `EcWolfTest` (command line with mods).
