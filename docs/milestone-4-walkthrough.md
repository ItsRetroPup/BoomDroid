# Milestone 4 walkthrough: setup wizard, library scan and new logos

BoomDroid now has a real home on your device: the **BoomDroid folder**. The first time it opens,
a setup wizard asks for file access and where the folder should live. Every time you come back
to the launcher, it scans the folder for games. The Games and Home tabs show what it really
found. The new **BD** icon and **BOOMDROID** wordmark replace the old text logo.

## What to try on the Thor

1. Open BoomDroid. The update keeps your old settings, but the wizard appears once because
   no folder has been chosen yet.
2. **Welcome**, then **File access**: A opens Android's "All files access" page. Switch it on and
   press Back. The wizard notices and moves on by itself.
3. **Folder**: internal storage (recommended) or the SD card, if one is in. A creates
   `BoomDroid/` there with `iwads/ mods/ saves/ configs/ art/` inside.
4. **Scan**: Freedoom is copied into `iwads/` and your games are listed. A starts playing.
5. Copy `doom2.wad` (or any Doom IWAD) into `BoomDroid/iwads` from your Mac, then come back
   to BoomDroid: Doom II appears on the Games tab, with Classic and Modern pins on Home.

## The pieces

### Logos
- **res/mipmap-anydpi-v26/ic_launcher.xml** plus **drawable-nodpi/ic_launcher_foreground_art.webp**:
  the app icon. An "adaptive icon" has a background layer (black) and a foreground layer (the BD
  logo). Each launcher cuts it to its own shape, so the logo is scaled to sit inside the middle
  area every shape keeps. The monochrome version is for Android 13's themed icons.
- **drawable-nodpi/boomdroid_wordmark.webp**: the wordmark, scaled down to 900 pixels wide.
  `nodpi` means "never rescale by screen density", because we size it ourselves.
  TopBar's `BoomLogo` and the in-game menu both draw it. The New Rocker font is gone.

### The folder and file access (library/)
- **StorageAccess.kt**: the engines open files by path with C's `fopen()`, so they need real
  file access. On Android 11 and newer that's "All files access", switched on in a Settings
  page. On Android 10 it's the classic permission pop-up.
- **DataFolder.kt**: remembers the chosen folder in SharedPreferences (a small name/value file
  Android keeps for each app). It also lists the places the folder could go. Android doesn't
  hand out "the SD card's path", but it gives each storage area's app folder, like
  `/storage/1234-ABCD/Android/data/...`. Cutting that at `/Android/` gives the card's top folder.

### The scan (library/)
- **WadInspector.kt**: reads a WAD's small directory of lump names and checks for names that
  only one game has (only Plutonia has CAMO1). This recognises every release of a game, from the
  1990s files to Steam and the 2024 re-release. A fingerprint of the whole file (SHA-1, the
  original plan) would only match the exact releases we listed. Heretic and Hexen are
  recognised only so they aren't mistaken for Doom. WadInspectorTest builds tiny fake WADs to
  check it.
- **Library.kt**: copies Freedoom into `iwads/` (moved here from milestone 2's engine code),
  then identifies every file there. It runs on a background thread when BoomDroid comes back
  to the front, and it only reads directories, so it's quick.
- **KnownGame.kt**: the six games v1 plays, in Games-tab order.

### Screens (ui/)
- **SetupWizard.kt**: the four steps from the approved mock-up. `step` holds where you are,
  and changing it swaps the step shown. A lifecycle observer re-checks the permission
  when you come back from Android's Settings page.
- **BoomDroidApp.kt**: shows the wizard until a folder is chosen and access is given, then
  runs the scan on every resume and shows the launcher.
- **LibraryCards.kt** (was SampleData.kt): turns the scan into Games-tab covers and, until
  profiles arrive in milestone 5, Classic and Modern pins on Home for each game found.

### Choosing your own folder (added before merging)
- **FolderBrowser.kt**: a D-pad folder picker. It starts with your storages; inside a folder
  you get "Use this folder", "Make a BoomDroid folder here", then the folders inside. B goes
  up a level. We list folders ourselves (we already have All files access) because Android's
  own picker is touch-first, refuses some folders, and gives a `content://` address the C
  engines can't open.
- **SetupWizard.kt**: the Folder step has a third card, "Somewhere else", which opens the browser.
- **SettingsScreen.kt**: Start now opens Settings, with one setting so far: the BoomDroid
  folder. After picking a new one you choose "Move my files" or "Just switch".
- **FolderMover.kt**: moves only BoomDroid's own subfolders, one file at a time. Same storage:
  an instant rename. Internal to SD card: copy, then delete the original only once the copy
  is complete. It never overwrites a file already in the new folder. The new folder is only
  remembered once everything has moved, so a failure leaves you on the old one.

### Engines
- Settings and saves now go in the BoomDroid folder (`configs/`, `saves/`) instead of the
  app's private folder. Your milestone 2 and 3 test saves stay in the old place.
