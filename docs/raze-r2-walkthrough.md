# Raze milestone R2: Build games in the library, folder import, headings

Goal: BoomDroid knows the Build games (Duke Nukem 3D, Blood, Shadow Warrior, PowerSlave...), finds
them in the BoomDroid folder, lets you add a game folder from inside the app, and lists them under
their own heading in the profile wizard. Playing them from a profile is R3. Plan:
https://claude.ai/artifact/K9VjcrASSUDCEzXSXX5a33

## The idea in one paragraph

A Doom game is one WAD file. A Build game is a whole folder (Blood is 161 MB in 30-odd files).
So the library now looks inside folders too, recognises each game by its main file's exact size
and CRC32 (the same table Raze uses), copies a picked folder into `iwads/`, and shows the
result as ordinary games in the Game step.

## Files

| File | What it does | Why |
|---|---|---|
| `library/KnownGame.kt` | Adds the 17 Build games, `GameFamily` (Doom / Build) and `requires` (an add-on needs its main game) | One field, `family`, drives the headings; `requires` hides an add-on whose main game is missing, because Raze couldn't start it |
| `library/BuildGames.kt` | Recognises a Build game's main file: size first (free), CRC32 only when the size matches | Names lie: both Redneck games are `REDNECK.GRP`, and shops rename add-ons. CRC results are remembered per file, so the scan that runs every time BoomDroid comes to the front doesn't re-read 45 MB |
| `library/Library.kt` | `findBuildGames`: walks `iwads/` up to 4 folders deep | Steam hides Shadow Warrior's files in `gameroot/`; the copy nearest the top wins when a game turns up twice (Steam has `SW.GRP` twice) |
| `library/GameFolders.kt` | `plan` decides which part of a picked folder is the game; `copy` copies it with progress and cancel | Your Steam folder is 551 MB, but the game is only `gameroot/`. `plan` is plain Kotlin, tested on a computer |
| `ui/CopyProgress.kt` | The "Adding your game folder" panel: bar, bytes, Cancel (B) | A Build folder takes a while from an SD card |
| `ui/ProfileEditor.kt` | Doom / Build headings, "+ Add a game folder" row, and the Engine step is skipped for Build games | Raze is the only engine for them, so the step would be a button press with one answer. Pills still show "Engine: Raze" |
| `ui/BoomDroidApp.kt` | Folder picker (`OpenDocumentTree`), runs the copy off the main thread, cancel, toasts what was found | Android's picker hands out `content://` addresses, so the copy reads through the ContentResolver, like the file import does |
| `ui/LibraryCards.kt` | Each Build game's colour (Duke orange, Blood crimson, Shadow Warrior red...) | Name cards look right before you have box art |

## How a folder copy stays safe

- It copies into a hidden `.<name>.partial` folder and renames at the end (renaming is instant),
  so a cut-short copy never leaves half a game for the scan.
- Every file is checked against the size Android reported.
- Cancel (or any error) deletes the partial folder and anything already finished in that run.
- If nothing in the copy is a game BoomDroid knows, it deletes the copy and says so.

## Not in R2 (on purpose)

- Starting a Build game from a profile (R3). A profile can be saved; pressing Play says it isn't ready yet.
  The debug `adb` door from R1 still works.
- Mods for Build games (R5) and the real controller layout (R4).

## Tests

`BuildGamesTest`, `GameFoldersTest` (your Steam Shadow Warrior layout, a flat Duke folder, a folder
of several games) and `LibraryBuildTest` (folders laid out like yours, with empty files of the real sizes).
