# Walkthrough: BoomDroid no longer bundles Freedoom or LibreQuake (0.13.1)

Until now the APK carried two free games: Freedoom (two Doom WADs, about 57 MB) and LibreQuake
(about 40 MB). On first start BoomDroid copied them into your `iwads/` folder. Now the APK has
no games at all, the same as for Doom or Quake: you add the files yourself (and the planned
"Add your games" setup step will help with that).

## What changed, file by file

- **`app/build.gradle.kts`**: the `prepareFreedoom` and `prepareLibreQuake` tasks are gone.
  They downloaded the two zips, checked their fingerprints (SHA-256) and unpacked them into the
  APK's assets before every build. With them gone the build no longer needs the internet for
  game data, and the APK is about 100 MB smaller. Version is now 0.13.1-beta.1 (code 131).
- **`app/src/main/librequake-fixes/`** (deleted): five sound files we added because LibreQuake
  0.09-beta was missing them. They only made sense while we shipped LibreQuake ourselves.
- **`library/Library.kt`**: the scan no longer copies anything out of the APK first. It only
  looks at what's in `iwads/`. Since it no longer reads the APK, it doesn't need a `Context`
  (Android's "handle to the app") any more, so `scan(folder)` takes just the folder.
- **`library/FreedoomSetting.kt`** (deleted), **`ui/SettingsScreen.kt`**, **`ui/AppData.kt`**:
  the "Show Freedoom" and "Show LibreQuake" switches existed so you could hide games you didn't
  choose to have. Now every game in your folder is one you put there, so there's nothing to
  hide: if you don't want Freedoom, delete its WAD. `AppData.visibleGames` and
  `visibleProfiles` were the filtered lists; screens now use `games` and `book.profiles`.
- **`library/KnownGame.kt`**: the `bundled` flag is gone. Freedoom 1, Freedoom 2 and
  LibreQuake are still known games, labelled "Free game" instead of "Free · bundled".
- **`library/QuakeGames.kt`**: LibreQuake looks exactly like full Quake from the outside
  (`id1/pak0.pak` and `pak1.pak`). Before, we knew it was LibreQuake because we had copied it
  ourselves and left a small stamp file. Now it can come from anywhere, so we also check for
  `id1/docs/README-IMPORTANT-LICENCE-INFO`, a file only LibreQuake's release has. The old stamp
  still counts, so a copy made by an older BoomDroid keeps its name. `QuakeGamesTest` has a new
  test for this.
- **`library/Art.kt`**: the box art for Freedoom and LibreQuake stays in the APK (it's our own
  small artwork, not game data). Art used to look at `bundled`; now it has its own short list
  of games with built-in covers.
- **`ui/SetupWizard.kt`**: the last setup step used to say "Copying Freedoom..." and then
  "Freedoom is ready to play". Now, on an empty folder, it says "No games yet" and where to copy
  game files, and its button reads "Continue" instead of "Start playing".
- **`README.md`**, **`assets/licenses/NOTICES.txt`**: say that no game data is included.

## What happens on a phone that had an older version

Nothing is deleted. The Freedoom WADs and the `iwads/LibreQuake/` folder an older version
copied in are now just files in your folder, so they keep showing as games (even if the old
Show switch had hidden them). Delete them from `iwads/` if you don't want them.
