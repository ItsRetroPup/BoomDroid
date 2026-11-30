# Raze milestone R3: play a Build profile (and the X menu)

Plan: https://claude.ai/artifact/K9VjcrASSUDCEzXSXX5a33

## Playing a Build game from a profile

Pressing A on a Build profile now starts Raze, the same way UZDoom starts for Doom profiles.

| Piece | What it does | Why |
|---|---|---|
| `ui/Play.kt` | The Raze branch: collects every Build game folder and calls `Raze.prepare` | An add-on (Duke It Out in D.C.) also needs its main game's files, which may sit in another folder, so Raze is told about all of them |
| `engine/Raze.kt` | `prepare(...)` writes `configs/raze/raze.ini` (settings and where the games are), the controller layout, and returns the Intent that opens the game screen | Same job `UzDoom.kt` does for UZDoom |
| `CommandLine.raze` | `-iwad Folder/FILE` (or `-cryptic` / `-route66` for the two add-ons that live inside their main game's folder), `-config`, `-savedir`, `-exec`, then the profile's extra words | Raze picks the game by the end of its path, so the folder name tells the two Redneck games apart |
| Saves | `saves/raze/<game>-<profile id>/`, one folder per profile | Same rule as UZDoom: a save from a modded profile never shows up in the plain game's load menu |
| Debug door | Removed (MainActivity and Raze.kt) | Real profiles can start Raze now; the adb door was only for R1 |
| Options step | The "Start on skill" row is only for Doom-family games | Doom's five skill names mean nothing in Duke or Blood; their own come with R5 |

Quit: the in-game menu's "Quit game" asks Raze to close the way a PC window's close button does, so it saves its settings first.

## X on a profile card: Edit, Duplicate, Delete

Before: X opened the wizard, and deleting meant going to the Options step and pressing A twice.
Now X opens a small menu over the home page with the profile's name and three rows:

- **Edit** opens the wizard as before.
- **Duplicate** copies the profile and its cover picture.
- **Delete** asks once more ("Press A again to delete"), because a profile's mods, order and art can't be brought back. Its saves stay on disk.
- **B** closes it, and the cursor returns to the card you were on.

Files: `ui/ProfileMenu.kt` (the menu), `ui/BoomDroidApp.kt` (opens it, and `duplicateProfile` / `deleteProfile`, now shared with the wizard's own buttons), `ui/HomeScreen.kt` (the hint says "X Manage").
The wizard's Options step keeps its Duplicate and Delete rows.

## Tests

`CommandLineTest` checks the Raze words (game by folder and file, the two in-folder add-ons, extra words last).
