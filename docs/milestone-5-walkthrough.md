# Milestone 5 walkthrough: game hubs, profiles and mods

Every game now has a **hub**, where you manage its profiles, mods and saves. A **profile** is
one way to play a game: an engine, a list of mods in load order, and a few options. Every game
starts with **Classic** (Chocolate Doom) and **Modern** (UZDoom).

The launcher is now **one screen of game covers**. Alex dropped the Home tab and pinning
(28 November): every game starts from its hub.

## What to try on the Thor

1. Each game has its own mods folder: `BoomDroid/mods/doom2` for Doom II, `mods/doom`,
   `mods/tnt`, `mods/plutonia`, `mods/freedoom1`, `mods/freedoom2`. Copy a mod into one from
   your Mac, or use **Import a file** in that game's hub. Mods left straight in `mods/` show in
   every hub's Mods section under "Not in a game's folder yet": A moves one into that game.
2. **The launcher**: A on a game opens its hub. LB and RB move between Profiles, Mods and Saves.
3. **Profiles**: A plays and X edits. **New profile** is the last card.
4. The profile form has four steps. LB and RB move between them, B goes back one, and Start saves:
   - **Engine**: Chocolate Doom or UZDoom.
   - **Mods**: the left column is this profile's load order, and the right column is everything
     else for this game. A on the right adds a mod. On the left, A picks a mod up (the D-pad
     moves it, A drops it), Y turns it off and on, and X removes it. Mods the engine can't load
     are greyed out.
   - **Options**: "Start on skill" skips the title screen. Extra arguments are for experts.
     When you're editing, Duplicate and Delete are here too.
   - **Name**: a suggestion from the first mod ("brutalv21.pk3" becomes "Brutal"). A to type.
5. Play the new profile, save, quit. The hub's **Saves** section lists that save under the profile.

## The pieces

### Profiles (library/Profiles.kt)
- **Profile**: a `data class` marked `@Serializable`. The Kotlin serialization plugin writes
  the code that turns it into JSON and back, so we never write that by hand.
- **ProfileBook**: every profile, plus which games already got their starter profiles. A starter
  you delete stays deleted instead of coming back on the next scan.
- **ProfileStore**: reads and writes `BoomDroid/configs/profiles.json`. The plan said a database
  (Room). A plain file is simpler for a short list, and it lives in the BoomDroid folder, so your
  profiles move and get backed up along with everything else. If the file is ever damaged, it's
  set aside as `profiles.broken-....json` rather than overwritten.
- **Saves**: each profile gets its own folder (`saves/uzdoom/doom2-1a2b3c4d`), because a save
  made with Brutal Doom crashes without it. Classic and Modern keep the folders they had before,
  so your earlier saves are still there.

### Mods (library/Mods.kt, Importer.kt)
- **Mods.scan** finds `.wad .pk3 .pk7 .zip .deh .bex` files in `mods/`, including folders inside it.
- **One folder per game** (Alex's choice): a hub shows exactly what's in its game's folder.
  BoomDroid used to guess from the maps inside each mod, but a weapons mod has no maps, so it
  turned up in every hub.
- **A folder counts as one mod.** Some mods come unzipped, as a folder with zscript and maps/
  inside (KYIV). UZDoom loads such a folder like a PK3. BoomDroid used to count every file inside.
- **Needs UZDoom?** PK3, PK7, ZIP files and folders always do. A WAD does if it contains lumps
  only ZDoom-family engines understand, such as DECORATE, ZSCRIPT or TEXTMAP.
- **Moving a loose mod** renames it into the game's folder (instant), and every profile that
  used it is pointed at the new place.
- **Importer** copies files from Android's file picker into the folder: game files go into
  `iwads/`, mods into the hub's game folder. It never overwrites a file, using "name (2).wad" instead.

### Starting a game (engine/Game.kt, CommandLine.kt)
- **Game** is the doorway between the launcher and the engines. The launcher fills one in from a
  profile (game file, save folder, mods), and ChocolateDoom / UzDoom turn it into their own
  command line. Neither engine needs to know what a profile is.
- **CommandLine.content**: `-file` for mods in load order, `-deh` for patches, `-skill`, then
  your extra arguments last so they can override anything.

### Screens (ui/)
- **AppData**: the games, mods and profiles in one value. It's read again every time BoomDroid
  comes to the front, so every screen redraws together.
- **BoomDroidApp**: which screen is showing (a `sealed class Screen`), saving profile changes,
  and the file picker.
- **GamesScreen**: the launcher's one screen, the game covers (Home.kt, Tab.kt and the tab
  switcher are gone).
- **HubScreen**: the hub from the mock-up.
- **ProfileEditor**: the four-step form. Your changes stay in a `draft` copy until you save, so
  backing out changes nothing. Typing boxes start as plain rows and turn into a text box only
  when you press A, so the D-pad never gets stuck inside the text.
