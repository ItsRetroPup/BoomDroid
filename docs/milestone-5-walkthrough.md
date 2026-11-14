# Milestone 5 walkthrough: profiles and mod load order

**Goal:** make a profile for Doom II with two mods, put them in a chosen order, press Play,
and have Chocolate Doom load them in exactly that order.

Milestone 4 could import mods but did nothing with them. This milestone adds **profiles**: a
saved way to play a game, made of the game plus an ordered list of mods. The launcher turns a
profile into the engine's command line.

## Why load order matters

A Doom mod is mostly a WAD full of lumps with the same names the game uses: `MAP01`, a
sprite called `TROOA1`, a song called `D_RUNNIN`. When the engine loads several files, it reads
them in turn, and **a lump in a later file replaces one with the same name from an earlier
file**. So:

- `maps.wad` then `music.wad`: you get maps.wad's levels with music.wad's songs.
- `music.wad` then `maps.wad`: if maps.wad has its own songs, those win instead.

That's why the profile editor lets you reorder mods, and why the tests check the order.

## The big picture

```
 Game list ── A on Doom II ──► Game screen
                                 Play Doom II            (no mods, as before)
                                 Profile 1  [Edit] ──────► Profile editor
                                 New profile                Play
                                                            Name: Profile 1
                                                            1. maps.wad  [▲][▼][✕]
                                                            2. music.wad [▲][▼][✕]
                                                            Add mod ─────────► Add a mod
                                                            Duplicate / Delete

 Play ─► launchGame(entry, profile)
           mods = profile.modIds → files → [maps.wad, music.wad]
           CommandLine.chocolateDoom(...)
             -iwad doom2.wad -file maps.wad music.wad -dehlump ... -savedir saves/.../profile-1
```

## New words

- **Back stack**: the list of screens you've opened, newest last. B goes back by removing the
  last one. Most apps work this way.
- **Database migration**: code that upgrades a database made by an older version of the app to
  the new layout, without losing what's in it.
- **TypeConverter**: a pair of functions that tell Room how to store a type it doesn't know
  (here a list of numbers) as one it does (text).
- **Immutable copy**: instead of changing an object, make a changed copy (`copy(...)` on a data
  class). It makes bugs where two parts of the app change the same object at once impossible.

## File by file

### `library/db/Profile.kt` (new)
The profile table: `id`, `name`, `game`, `modIds` (the load order) and `createdAt`.

It also has small functions that return a changed copy: `moved(index, by)` for ▲/▼,
`withMod` (adds at the end, so a new mod loads last), `withoutMod`, and the naming rules
`nextName` ("Profile 1", "Profile 2"...) and `copyName` ("Maps (copy)", "Maps (copy 2)").

**Why put that logic here and not in the screen?** Plain functions on a data class can be unit
tested in milliseconds, with no phone and no UI. The screen just calls them.

**Why `modIds` and not a separate table?** The "proper" database design is a second table with
one row per (profile, mod, position). For a short list that's only ever read and written whole,
one text column is simpler and easier to follow. If profiles ever need to be searched by mod,
we can switch, with a migration.

### `library/db/Converters.kt` (new)
Turns `[7, 3]` into the text `"7,3"` and back. Room calls these automatically because of the
`@TypeConverters(Converters::class)` line on the database. Bad text (`"7,oops"`) is skipped
instead of crashing the app.

### `library/db/ProfileDao.kt` (new)
Watch all profiles (a Flow, like milestone 4's file list), insert, update, delete. `@Update`
finds the row by its `id` and saves every column.

### `library/db/LibraryDatabase.kt` and `Schema.kt` (changed / new)
The database goes from **version 1 to 2**. Everyone who ran milestone 4 already has a
version 1 `library.db` with their imported files in it. If we only bumped the number, Room
wouldn't know how to get from 1 to 2 and would refuse to open the database.

`MIGRATION_1_2` tells it how: run one `CREATE TABLE` for the new profiles table and leave
`game_files` alone. The SQL lives in `Schema.kt` so a unit test can check it.

Room checks the result very strictly: every column's name, type and `NOT NULL` must match what
it would have created itself. That's the risky part of a hand-written migration, so:

- `exportSchema = true` plus `ksp { arg("room.schemaLocation", ...) }` in `app/build.gradle.kts`
  makes Room write its own description of the tables to `app/schemas/.../2.json` at build time.
- `ProfileSchemaTest` reads that file, picks out Room's own `CREATE TABLE` for profiles, and
  compares it with ours. If someone changes `Profile` and forgets the migration, the test fails
  on GitHub before anyone installs a broken build.

The `app/schemas` folder appears the first time you build in Android Studio. It's worth
committing: each version's file is a record of what the database looked like then.

### `engine/CommandLine.kt` (new)
Builds Chocolate Doom's argument list from the IWAD, the mods in order, and the settings and
save folders. The mod part:
- `-file a.wad b.wad`: the PWADs, in profile order.
- `-dehlump`: also apply DeHackEd patches stored *inside* those WADs. Many mods put their
  weapon and monster changes there, and Chocolate Doom ignores them unless asked.
- `-deh x.deh y.deh`: separate patch files, in profile order.

One limit: Chocolate Doom always applies `.deh` files before the WADs' built-in patches. The
order is exact among the WADs and among the `.deh` files, which is what matters in practice.

PK3 files are left out: Chocolate Doom can't read them. The Add-a-mod screen doesn't offer
them, and says how many it's hiding.

### `engine/ChocolateDoom.kt` (changed)
`arguments` takes the profile's mods and id. **Each profile gets its own save folder**
(`saves/chocolate-doom/profile-<id>`). A save made with a map pack refers to that pack's
levels, so loading it without the pack crashes or shows the wrong level. Separate folders keep
each load menu tidy. Playing without a profile still uses the game's folder, so your existing
saves are where they were.

### `ui/Components.kt` (new)
`ListCard` (moved out of the game list), plus `SmallButton` (the ▲ ▼ ✕ and Edit buttons) and
`SectionLabel`. Both card types share one piece of behaviour, `selectable`: grow and outline when
focused, react to the A button, and optionally grab focus when the screen opens. Sharing it
means every screen feels the same with a controller.

### `ui/BoomDroidApp.kt` (new)
The frame around every screen: the orange title, the hint line, the status line at the bottom,
and **navigation**.

- `Screen` is a sealed interface: `Games`, `Game(game)`, `EditProfile(id)`, `AddMod(id)`.
- `stack` is a `mutableStateListOf<Screen>`. Opening a screen adds to it, `back()` removes the
  last one, and because it's Compose state, the UI redraws with whatever is now last.
- `BackHandler` catches Android's Back. On a handheld, **B** is Back: Android turns an
  unhandled B press into Back by itself.
- Screens get their data from the database lists every time they draw, never a saved copy.
  So after `onChange` saves a profile, the Flow sends the new list, and the editor redraws
  with the new order. No screen ever shows something that isn't saved.
- `AppActions` collects everything that changes saved data. `MainActivity` provides them, and
  the screens just call them, the same "screens report, someone else decides" idea as before.

### `ui/GameListScreen.kt` (changed)
Now only the list. A on a game opens its Game screen (one extra press to play, but it's where
profiles live). The subtitle shows how many profiles a game has.

### `ui/GameScreen.kt` (new)
"Play" with no mods first (it has the focus, so A, A still plays straight away), then each
profile as a row: the card plays it, and **Edit** (press Right) opens the editor. Then
"New profile".

### `ui/ProfileScreen.kt` (new)
The editor. Every change saves immediately; there's no Save button to forget.
- **Rename** swaps the card for a text box, focuses it, and opens the on-screen keyboard. The
  keyboard's Done key saves.
- **Load order rows**: name, kind, and ▲ ▼ ✕. Each row is wrapped in `key(mod.id)`, so when a mod
  moves, its row (including the button you're on) moves with it. Pressing ▲ three times moves a
  mod up three places without having to chase it.
- **Delete** asks for a second A press, because it can't be undone.

### `ui/AddModScreen.kt` (new)
The imported mods that Chocolate Doom can load and that aren't in the profile yet. Picking one
adds it at the end and goes back to the editor.

### `MainActivity.kt` (changed)
Watches profiles as well as files, provides the `AppActions`, and `launchGame` now looks up the
profile's mods in order. A mod whose file has disappeared is skipped instead of stopping the
game from starting.

### Tests (new)
- `ProfileTest`: moving, adding, removing, the naming rules and the converter (11 tests).
- `CommandLineTest`: no mods, **two mods in order**, the same two reversed, `.deh` order, and
  PK3s left out (5 tests).
- `ProfileSchemaTest`: the migration matches Room (1 test).

With milestone 4's 15, that's 32. They all passed on a PC before pushing.

## How to test it on the Duo

1. Install over milestone 4. Your imported files should still be there: that's the migration
   working.
2. Import two Doom II PWADs if you don't have any yet (Import files, at the bottom).
3. Doom II, then New profile. The editor opens with "Profile 1".
4. Add mod twice. Check the order shows 1 and 2, then use ▲ on the second to swap them.
5. Rename it (A on the name, type, Done).
6. Play. The engine loads both. If the two mods change the same thing (for example both have
   music), the second one's version is what you should see or hear. Swap the order to check
   the other one wins.
7. Back on the Doom II screen, the profile shows "maps.wad, then music.wad" in load order.
8. Duplicate, then Delete the copy (A twice).
