# Milestone 4 walkthrough: library and WAD import

**Goal:** highlight *Doom II* in the launcher, press A, pick your own `doom2.wad`, and then
play MAP01, exactly the way Freedoom already works.

Milestone 3 could only play the two Freedoom files built into the APK. This milestone teaches
BoomDroid to take in *your* files: it copies them, works out what each one is, remembers them
in a small database, and puts the right ones on the game list.

## The big picture

```
 press A on "Doom II" (locked)  or  "Import files"
   │
   ├─ Android's file picker opens (not our screen: Android's own)
   │     you pick doom2.wad  → we get back a content Uri, not a path
   │
   ├─ Importer (background thread)
   │     1. copy the Uri's bytes → files/import.partial, computing SHA-1 as we go
   │     2. same SHA-1 already in the database? → "already imported", stop
   │     3. WadInspector reads the header + lump names → IWAD, Doom II
   │     4. rename into files/iwads/doom2.wad
   │     5. insert a row into library.db
   │
   ├─ Room notices the new row → the Flow sends a new list → the screen redraws:
   │     "Doom II · Ready"
   │
   └─ press A on Doom II → ChocolateDoom.arguments(...)  → EngineActivity, same as milestone 3
                            -iwad files/iwads/doom2.wad
                            -savedir files/saves/chocolate-doom/doom2.wad
```

## New words

- **Storage Access Framework (SAF)**: Android's system file picker. Apps don't get to
  browse your storage freely any more; instead *you* pick a file, and the app gets
  permission to read just that one.
- **Content Uri**: what the picker hands back, something like
  `content://com.android.providers.downloads.documents/document/42`. Think of it as a
  ticket for one file. You read it through `contentResolver.openInputStream(uri)`. It is not
  a path, and C code can't `fopen()` it.
- **Lump**: one named item inside a WAD file, such as a map (`MAP01`), a sound (`DSPISTOL`)
  or a picture (`TITLEPIC`). Names are up to 8 characters.
- **SHA-1**: a 40-character fingerprint of a file's contents. Two files with the same bytes
  always have the same SHA-1, whatever their names. We use it to spot duplicates.
- **Room**: Google's library on top of SQLite (the small database built into every Android
  phone). You describe tables as Kotlin classes, and Room writes the SQL plumbing for you.
- **Entity / DAO**: an *entity* is a class that becomes a table. A *DAO* (data access object)
  is an interface listing the queries you want; Room generates the code behind it.
- **KSP**: Kotlin Symbol Processing. A build-time tool that reads your annotations
  (`@Entity`, `@Dao`...) and generates code. Room's compiler runs through it.
- **Flow**: a stream of values over time. A Room query that returns `Flow<List<...>>` sends
  a fresh list every time the table changes.

## File by file

### `library/KnownGame.kt` (new)
The list of games BoomDroid knows about: their title, their usual file name, and which engine
runs them. Freedoom 1 and 2 are marked `bundled` (they ship in the APK). Doom, Doom II, TNT and
Plutonia run on Chocolate Doom. Heretic and Hexen are marked UZDoom, which comes in milestone 6.

**Why an enum?** The game list shows these in a fixed order, and the database stores a game
by its enum name (`"DOOM2"`), which never changes even if we reword a title.

This replaces `data/Game.kt` from milestone 1, which was a hard-coded placeholder list.

### `library/WadInspector.kt` (new)
Works out what a file is by looking inside it, never by trusting its name (people rename
files, and plenty of mods are called `doom2.wad`).

A WAD file starts with a 12-byte header:

| Bytes | Meaning |
|-------|---------|
| 0–3   | `IWAD` (a full game) or `PWAD` (a "patch", meaning a mod) |
| 4–7   | how many lumps it holds |
| 8–11  | where in the file the directory (the list of lumps) starts |

The numbers are **little-endian**: the smallest byte comes first, the way PC processors store
numbers. `ByteBuffer.order(LITTLE_ENDIAN)` reads them correctly.

The directory is 16 bytes per lump: position, size, then the 8-character name. We only need the
names. `inspect` checks that the directory actually fits inside the file before reading it, so a
broken or fake file is treated as unknown instead of crashing the app.

For an IWAD, `identify` checks for tell-tale lumps, most specific first:
- `FREEDOOM` plus `E1M1` or `MAP01`: Freedoom Phase 1 or 2
- `TITLE`, `MAP01` and `WINNOWR`: Hexen
- `TITLE`, `E1M1` and `MUS_E1M1`: Heretic
- `MAP01` and `REDTNT2`: TNT. `MAP01` and `CAMO1`: Plutonia
- just `MAP01`: Doom II. Just `E1M1`: Doom

**Why that order?** Every Doom II-style IWAD has `MAP01`, so "has MAP01 means Doom II" must be
checked *last*, or TNT and Plutonia would be mistaken for Doom II. This is the same approach
GZDoom uses.

PK3 files are really zip files, so they start with the zip signature `PK\3\4`. DeHackEd patches
(`.deh`, `.bex`) are plain text with no header, so for those we do go by the file extension.

### `library/Storage.kt` (new)
Decides where files live: `iwads/`, `mods/`, `saves/` and `configs/` inside
`Android/data/io.github.itsretropup.boomdroid/files/`.

**Why there?** Android gives every app that folder without asking for a permission, it's
removed cleanly on uninstall, and you can see it from a computer over USB to back up saves.

Its `init` block moves milestone 3's settings and saves into the new layout once, and deletes
the old internal copies of Freedoom (they're re-copied from the APK when you next play), so you
don't keep 57 MB twice.

### `library/db/GameFile.kt`, `GameFileDao.kt`, `LibraryDatabase.kt` (new)
The Room database, in three parts:
- `GameFile` is the table: name, path, kind, game, size, SHA-1, import time. The **unique
  index** on `sha1` means the database itself refuses a duplicate, as a second safety net.
- `GameFileDao` lists the three things we do: watch every row (`observeAll`, a Flow), look up by
  SHA-1, and insert. Functions marked `suspend` run off the main thread.
- `LibraryDatabase` ties them together and makes sure the whole app shares one database
  connection (`@Volatile` plus `synchronized` stop two threads from opening it at once).

**Why a database and not just scanning the folders?** Scanning means re-reading every file's
header each time the app opens. The database remembers what each file is, and milestone 5 needs
to attach more information (which mods go with which game, and in what order).

### `library/Importer.kt` (new)
Takes a picked file's Uri and does the five steps in the big picture.

Some details worth knowing:
- It **copies first, then inspects**. The Uri might point at a cloud drive or an SD card that
  is slow or goes away, so we get our own copy immediately.
- The copy and the SHA-1 are done **in one pass** in 64 KB chunks, so a 14 MB `doom2.wad` is
  read only once.
- The file is copied to `import.partial` and only *renamed* to its real name at the end.
  Renaming is instant, so an interrupted import never leaves a half-written WAD behind.
- `uniqueFile` replaces unusual characters in the name, so a name like `../../x` can't write
  outside our folder, and adds " (2)" if a file with that name already exists.
- Every outcome becomes an `ImportResult`, a **sealed interface**: Kotlin knows every possible
  kind, so the `when` that turns them into messages must handle each one.

### `library/Library.kt` (new)
`buildLibrary` turns database rows into the game list: one entry per `KnownGame`, each either
**Bundled** (Freedoom), **Ready** (imported, engine available), **NeedsEngine** (Heretic/Hexen
for now) or **Locked** (not imported yet). It's a plain function with no Android code, so it's
easy to test and to preview.

### `ui/GameListScreen.kt` (rewritten)
Shows the entries plus an **Import files** row at the end. Pressing A:
- on a Ready or Bundled game launches it (as before),
- on a Locked game opens the file picker, so "unlock Doom II" is one press,
- on Import files opens the picker too,
- on a NeedsEngine game explains that UZDoom comes later.

The status line shows, in order of importance: a launch in progress or failing, then the last
import result, then a hint about the highlighted game.

### `MainActivity.kt` (changed)
- `registerForActivityResult(OpenMultipleDocuments())` sets up the file picker. It has to be
  registered when the Activity is created, not when you press the button, because Android may
  close and recreate our app while the picker is open, and the result must still find its way
  back.
- We ask for `*/*` (every file type) because WADs have no official file type the picker knows.
- `collectAsState` turns the database's Flow into Compose state, so a new import appears on
  screen with no extra code.
- `importFiles` imports each file in turn inside `lifecycleScope`, updating the status line
  ("Importing file 2 of 3...").
- `launchGame` now handles imported games: their file is already on disk, so it just checks the
  file is still there.

### `engine/ChocolateDoom.kt` (changed)
- Uses the new `configs/` folder.
- Adds `-savedir saves/chocolate-doom/<game>`, so each game has its own save slots and Doom II's
  saves can't overwrite Freedoom's. The folder is named after the game's usual IWAD name, the
  same name Chocolate Doom used on its own in milestone 3, so your existing saves carry over.

### `app/src/test/.../WadInspectorTest.kt` (new)
Fifteen **unit tests**: small checks that run on the build machine in a second, with no phone.
`fakeWad` writes a tiny WAD containing only the lump names a test needs, because we can't put
real commercial WADs in the repository. Tests cover every game rule, PWADs, PK3s, .deh files,
random files and a WAD with a damaged header.

Run them with `./gradlew testDebugUnitTest`. GitHub Actions runs them before building the APK.

### `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts` (changed)
- **KSP** plugin `2.2.0-2.0.2`. The first half must match our Kotlin version (2.2.0).
- **Room** 2.7.2: `room-runtime` (the library), `room-ktx` (coroutine and Flow support) and
  `room-compiler` through `ksp(...)`, which runs only while building.
- **lifecycle-runtime-ktx** for `lifecycleScope`.
- **JUnit** 4.13.2 for the tests (`testImplementation` means it's not in the APK).
- `versionCode` 2 and `versionName` `0.4.0-m4`.

### `.github/workflows/build.yml` (changed)
A new "Run unit tests" step before the APK build.

## Fix: "the file picker isn't showing my WAD files"

The first test build on the Duo opened the picker, but the WADs weren't in it. Three changes:

### `library/GameFilePicker.kt` (new)
Our own version of the picker contract. It extends `OpenMultipleDocuments` and adds two
extras to the Intent:
- `EXTRA_INITIAL_URI` set to the Download folder, where files copied onto a handheld usually
  land (yours are in `Download/doom wads`). By default the picker opens on
  **Recent**, which only lists photos, videos and recent downloads, so a WAD never shows there.
  That makes it look as if your files are missing.
- `android.content.extra.SHOW_ADVANCED`, which makes some versions of the picker show
  "Internal storage" without you having to switch it on in its menu first.

**Teaching moment:** in Kotlin, as in Java, `/** ... */` is a comment, and the comment ends at
the first `*/`. The text `"*/*"` contains `*/`, so writing it inside a `/** */` comment would end
the comment halfway and the compiler would complain about strange code. That's why the comment
next to `ALL_FILES` uses `//` lines.

### `Importer.syncFolders()` (new)
Android hides every app's `Android/data` folder from the picker (since Android 11). If your
WADs live inside another Doom app's folder, no picker can ever show them. The way around this
is to copy them with a computer over USB into **BoomDroid's own** folder:
`Android/data/io.github.itsretropup.boomdroid/files/iwads/` (or `mods/`).

`syncFolders` runs every time the launcher comes to the front (`onResume`). It:
- lists the files in `iwads/` and `mods/`,
- skips the ones the database already knows (by path, so it's quick),
- inspects and fingerprints new ones and adds them, the same way an import does,
- removes rows whose file has been deleted.

A **Mutex** makes sure an import and a folder check never run at the same time, otherwise
the folder check could grab a file the import had just moved into place.

### `Importer.import` (changed)
If you re-import a file whose earlier copy was deleted, it used to say "already imported"
forever. Now it forgets the stale row and imports the file again.

## Fix: no music

Doom II played, but silently. The cause is a one-liner in Chocolate Doom's `M_TempFile`:
before playing a song, the engine converts it to a standard MIDI file, writes it to a temporary
file called `doom.mid`, and reads it back. It puts that file in the folder named by the
`TMPDIR` **environment variable**, or in `/tmp` if `TMPDIR` isn't set. On a PC `/tmp` always
exists. Android has no `/tmp` that apps can write to, so writing the song failed and nothing
played. (Freedoom's songs go through the same path, so they were silent too.)

### `engine/EngineActivity.kt` (changed)
`onCreate` now calls `Os.setenv("TMPDIR", cacheDir.absolutePath, true)` before
`super.onCreate`.
- An environment variable is a `name=value` setting that every piece of code in a process can
  read. C reads one with `getenv("TMPDIR")`.
- Kotlin and the C engine run in the same process, so a variable Kotlin sets is one C sees.
- It must happen *before* `super.onCreate`, because that's where SDL starts the C code.
- `cacheDir` is the app's private scratch folder. It's always writable, and Android may empty
  it when storage is low, which is fine for a file rewritten for every song.

## Fix: Y opened the automap at "press y to quit"

Doom asks some questions with a message that wants the keyboard key **Y**. Chocolate Doom
already lets the fire button (A or RT) mean yes and use (B) mean no, but on a handheld the
natural thing is to press **Y**, and Y is our automap button. So the automap opened behind
the question.

### `cpp/chocolate-doom/boomdroid_input.c` and `CMakeLists.txt` (changed)
The same linker trick as milestone 3's "A fires too", this time on Chocolate Doom's own
function `M_Responder`: the menu's "here's an input event, do you want it?". The link option
`-Wl,--wrap=M_Responder` sends the game loop's calls to our `__wrap_M_Responder` first.
- While a yes/no message is showing (`messageToPrint && messageNeedsInput`, two of Chocolate
  Doom's own variables) and Y goes down, we hand the menu a pretend keyboard "y" instead.
- Then, until you let go of Y, we clear Y's bit from the controller events. Otherwise the
  still-held button would open the automap the moment the question closed.
- `ev->data1` is a **bitfield**: one bit per button, `1 << n` is button n's bit, `&` tests it,
  and `&= ~bit` clears it.

I checked on a PC build that the game loop's call now goes to `__wrap_M_Responder`.

## How to test it on the Duo

1. Install over the milestone 3 build. Freedoom should still have your saves and controls.
2. Copy `doom2.wad` onto the device (Downloads is fine).
3. Highlight **Doom II** and press A. The picker should open in Download
   (not on Recent). Open `doom wads` and pick the file. The status line says
   "doom2.wad: Doom II unlocked." and the card's badge changes to **Ready**.
4. Press A on Doom II. MAP01 starts.
5. Save a game, quit, start Freedoom: Phase 2 and open the load menu. Doom II's save shouldn't
   be there, because each game has its own save folder.
6. Import `doom2.wad` again. It says "already imported."
7. Over USB, copy a WAD into `Android/data/io.github.itsretropup.boomdroid/files/iwads/`, then
   come back to BoomDroid. It says "Found 1 new file" and that game unlocks.
8. Music plays in Doom II (and in Freedoom). It's Chocolate Doom's built-in OPL synthesizer,
   so it sounds like a 1993 Sound Blaster card.
9. In a game, press Start, choose Quit Game, and press **Y**: you're back at the launcher.
   Try again with **B**: the question closes and you keep playing.
