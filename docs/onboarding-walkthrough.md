# Walkthrough: the data folder wizard

**Goal:** on first launch, pick one folder for everything BoomDroid keeps: games, mods, saves and
settings. SD cards are allowed. BoomDroid moves what you've already imported into it, then
scans it and adds any games and mods it finds.

Until now everything lived in `Android/data/io.github.itsretropup.boomdroid/files/`. That
folder needs no permission, but it has two problems:
- Android hides it from most file managers.
- Android deletes it when you uninstall the app, saves included.

## The big picture

```
 First launch (or "Data folder" at the bottom of the game list)
   Choose a data folder
     Internal storage   /storage/emulated/0/BoomDroid     <- suggested
     SD card            /storage/1A2B-3C4D/BoomDroid      <- one per card found
     Choose another folder  (Android's folder picker)
     Keep files inside the app  (the old place, no permission)
        │
        ▼ needs permission?  ── Android 11+: "All files access" in Settings
        │                    └─ Android 10: the storage pop-up
        ▼
   Moving your files... 12 of 40      FolderMover: old folder → new folder, library paths updated
   Looking for games and mods...      Importer.syncFolders: scans the whole new folder
   All set. Found 3 new games and mods.   [Start]
```

## New words

- **Storage volume**: one storage device: internal storage, or an SD card. Each has a top folder,
  like `/storage/emulated/0` (internal) or `/storage/1A2B-3C4D` (an SD card, named after its id).
- **Scoped storage**: Android 10 and newer limit what apps may see outside their own folder.
  Normally an app gets *one file at a time* through the picker, as a content `Uri`, not a path.
- **All files access** (`MANAGE_EXTERNAL_STORAGE`): the Android 11+ permission that lifts that
  limit, so an app can use ordinary paths anywhere on shared storage. The player switches it on
  in Settings, so the app can't grant it to itself. Google Play only allows it for some kinds of
  app; BoomDroid is released on GitHub, like the emulator frontends that also use it.
- **SharedPreferences**: a small key/value settings file Android keeps for each app.

## Why the permission is needed

The Doom engines are C programs that open files with `fopen("/path/to/doom2.wad")` and write
saves the same way. A `Uri` ticket from the picker can't be opened by `fopen`, and an engine
writes new files (saves, settings) as it goes, which can't be done through tickets either. So a
folder you choose needs real paths, and outside an app's own folder that takes All files access.

That's also why "Keep files inside the app" stays as a choice. It works without any
permission, as before.

## File by file

### `library/FolderPaths.kt` (new)
Plain Kotlin path rules, tested on a PC by `FolderPathsTest`:
- `pathForTreeId`: Android's folder picker answers with an id like `primary:Games/BoomDroid` or
  `1A2B-3C4D:BoomDroid`. Before the colon is the volume, after it the folder inside. With a map
  of where each volume is mounted, that becomes `/storage/emulated/0/Games/BoomDroid`. A
  cloud drive has no mount, so it gets `null` and the wizard says that folder can't be used.
- `rebase`: where a file ends up after the move. Same place relative to the new folder. Note
  the check for `"$old/"` with the slash: `/a/BoomDroid2` must not count as inside `/a/BoomDroid`.
- `isScannedFolder` / `isScannedFile`: what the scan looks at.
  - Folders: skip `saves/`, `configs/` and hidden folders (names starting with `.`).
  - Files: game and mod extensions only (`.wad`, `.pk3`, `.deh`...). A `.zip` counts only
    inside `mods/`, because plenty of `.zip` files aren't mods.
- `volumeRootOf`: the top folder of a storage volume, worked out from one of our app folders
  (explained under `DataFolder` below).

### `library/DataFolder.kt` (new)
Everything about *which* folder:
- `chosen` / `save`: the choice, kept in SharedPreferences. `null` means the wizard hasn't run.
- `suggestions`: `BoomDroid` on internal storage and on each SD card. **How do we find SD
  cards?** `getExternalFilesDirs()` returns our app folder on every volume, like
  `/storage/1A2B-3C4D/Android/data/<app>/files`. Everything before `/Android/` is that volume's
  top folder. The same trick names the volumes for `folderFromPicker`.
- `hasAccess`: our own app folders always work. Otherwise:
  - Android 11+: `Environment.isExternalStorageManager()`.
  - Android 10 and older: the classic permission.
- `isUsable`: access, plus the folder exists and can be written. If an SD card is removed, the
  next launch shows the wizard with an explanation instead of an empty game list.

### `library/Storage.kt` (changed)
`root` is now the chosen folder, or the old app folder until the wizard has run. Everything
else (the engines, the importer) already asked `Storage` for its folders, so they all follow
the choice with no other changes. `root` can also be passed in directly. That's how the mover
can name the old and the new folder at the same time.

### `library/FolderMover.kt` (new)
Moves everything from the old folder to the new one, keeping the layout, then updates each
library row whose file moved. The rules that keep your files safe:
- **One file at a time.** On the same storage, a move is a rename and takes no time.
- **Between storages** (internal to SD card) a rename is impossible. The file is copied to
  `name.partial`, renamed into place, and only then is the original deleted. If the move is
  interrupted, every file is still complete in one place or the other.
- **Never overwrite.** If the new folder already has a file with that name, the old one stays
  where it was and the library keeps pointing at it.
- **Not into itself.** Moving `/BoomDroid` into `/BoomDroid/new` would chase its own tail,
  so it's refused with a message.

`FolderMoverTest` checks all four with real files in a temporary folder and a pretend
database (`FakeDao`, a list in memory that acts like the DAO).

### `library/db/GameFileDao.kt` (changed)
`@Update`: save a changed row (here, its new path). Room finds the row by its `id`.

### `library/Importer.kt` (changed)
`syncFolders` now walks the *whole* data folder, using `walkTopDown()`. `onEnter` decides which
folders it goes into, and `isScannedFile` filters the files. So a WAD you copy to
`BoomDroid/doom wads/` is added **where it is**. Nothing is moved, because it's your folder and
you organise it how you like. Imports through the file picker still go into `iwads/` and `mods/`.

### `ui/OnboardingScreen.kt` (new)
The wizard's screens. `SetupStep` is a sealed interface for the four steps: `Choose`,
`NeedsPermission`, `Working` (a progress bar) and `Done`. The screen only shows the step it's
given and reports presses. `MainActivity` decides what happens next, the same "screens
report, someone else decides" idea as `AppActions`.

On first run, B doesn't back out, because there's no game list to go back to. From "Data
folder" it does.

### `MainActivity.kt` (changed)
- On start: no folder chosen, or the folder isn't usable any more? Show the wizard.
- `chooseFolder` → permission check → `moveTo`, which runs in the background:
  1. Create the folder.
  2. Move the files.
  3. Save the choice.
  4. Scan the folder.

  If anything fails, the wizard goes back to the choice with the reason, and since the choice
  is only saved after the move, your files are where they were.
- The permission:
  - Android 11+ opens the All files access screen. When you come back, `onResume` checks again
    and carries on by itself.
  - Android 10 shows the usual pop-up (`RequestPermission`).
- `onResume` doesn't scan while the wizard is open. Scanning a folder that's being moved, or
  one that can't be read, would wrongly decide every file had been deleted.

### `ui/Components.kt` (changed)
The first test on the Duo opened the wizard with nothing highlighted. Cards ask for focus as
soon as they appear, but on the app's very first frame the window can't take focus yet, and
the request is quietly ignored. The game list never hit this, because its rows appear a moment
later. Now `selectable` keeps asking every 50 ms, for up to a second, until the card really
has focus.

### `AndroidManifest.xml` (changed)
`MANAGE_EXTERNAL_STORAGE`, the classic storage permissions limited to Android 10 and older
(`maxSdkVersion="29"`), and `requestLegacyExternalStorage`, which makes the classic permission
reach real paths on Android 10 (the Odin).

### `ui/GameListScreen.kt` (changed)
A "Data folder" row at the bottom opens the wizard again to move everything elsewhere.

### Tests
`FolderPathsTest` (9) and `FolderMoverTest` (3): 54 in total.

## How to test it on the Duo

1. Install over milestone 6. The wizard appears instead of the game list, because no folder
   has been chosen yet.
2. Pick **Internal storage**. Android's All files access screen opens: turn BoomDroid on,
   press Back. The wizard moves your games, mods and saves, then says what it found.
3. Start. Your games, profiles and saves are all there. Play a saved game to check.
4. On a computer (or a file manager), look in `BoomDroid/`: `iwads`, `mods`, `saves`, `configs`.
   Copy a new WAD into `BoomDroid/` (any folder inside it), go back to BoomDroid, and it appears.
5. With an SD card in: **Data folder**, then **SD card**. Everything moves to the card (this
   takes a while for big IWADs). Play again.
