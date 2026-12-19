# Custom saves and shortcuts folders: walkthrough

Until now, saves always went in `saves/` and launch shortcuts in `shortcuts/`, both inside the
BoomDroid folder. Now each one can live in a folder of your own, picked in Settings:

- **Saves folder**: point it at a folder a sync app (Syncthing, say) shares with your other
  devices, and your saves follow you.
- **Shortcuts folder**: point it at your frontend's game folder (for example `ROMs/boomdroid` for
  ES-DE), so the frontend finds your profiles without any extra setup.

If you never touch them, nothing changes: the default is still inside the BoomDroid folder.

## The files, one by one

### `library/CustomFolders.kt` (new)

The one place that knows where saves and shortcuts go.

- `Kind` lists the two folders you can move. Each knows its key in the settings file and its
  default name inside the BoomDroid folder.
- Only a *custom* choice is stored. "Nothing stored" means "the default", which is worked out
  from the BoomDroid folder every time. **Why:** if you move the BoomDroid folder, a default
  saves folder moves with it, instead of pointing at the old place.
- `init(context)` reads the choices once at start-up and keeps them in memory. **Why:** saving
  profiles (which rewrites the shortcuts) and building a game's command line happen in code that
  has no Android `Context`, so they can't read SharedPreferences themselves.
- `problem(...)` says why a folder can't be used. For saves it refuses the BoomDroid folder itself
  and its `configs/`, `iwads/`, `mods/` and `art/` folders. **Why:** saves are stored in one folder
  per engine (`uzdoom/`, `raze/`...) and `configs/` already has folders with those exact names, so
  the two would get mixed together.

### `library/Profiles.kt`, `engine/Game.kt`, `ui/Play.kt`

`saveFolder` used to take the BoomDroid folder and add `saves/` itself. Now it takes the saves
folder directly, and `Play.kt` passes `CustomFolders.saves(...)`. **Why:** the profile shouldn't
need to know where the saves folder is, only what its own folder inside it is called.

### `library/Shortcuts.kt`

- `sync` now takes the shortcuts folder itself, so it works for any folder.
- New `clear(folder)` removes the `.boomdroid` files from a folder, and the folder too if that
  leaves it empty. It never touches other files. **Why:** when shortcuts move, a frontend would
  otherwise keep listing the old copies.

### `library/FolderMover.kt`

- The moving loop is now shared (`moveFolders`), used by the BoomDroid folder move and the new
  `moveSaves`.
- `moveSaves` only moves the engines' own folders. **Why:** a sync folder might hold other files
  that aren't ours to move.
- Moving the BoomDroid folder now also removes the old `shortcuts/` folder (a bug left over from
  the beta: the old shortcuts stayed behind).

### `ui/FolderBrowser.kt`

Two optional settings: the name for "Make a ... folder here" (saves suggest "BoomDroid Saves"),
and a "Use the default folder" row at the top of the storages list, which is how you go back.

### `ui/SettingsScreen.kt`

Two new rows under Storage, showing the folder in use ("(default)" when it hasn't been changed).

- Saves: browse, then "Move your saves there?" (Move my saves / Just switch / Cancel), like the
  BoomDroid folder.
- Shortcuts: browse, and that's it. The new shortcuts are written first and only then are the old
  ones removed, so if writing fails your frontend still has the old ones.

The choice is only saved once everything worked, so a failure leaves BoomDroid on the old folder.
