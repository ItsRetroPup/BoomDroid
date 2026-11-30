# R5 walkthrough: mods and options for Build games

## What you get
- **Mods step for Build games.** Each game has its own mods folder (`mods/duke3d/`, `mods/blood/`...). It lists `.grp`, `.zip`, `.pk3`, `.pk7`, `.con` and `.def` files and folders. Load order works like Doom: later wins.
- **Start on this map.** Single `.map` files in a game's mods folder are not mods. They show up as one "Start on this map" row, where A cycles through none and each map.
- **Options for Build games:** Look (Classic or Smooth), Always run (On or Off), Extra arguments.
- **No skill row for Build games.** Raze can't be told a skill from outside. It only accepts one from its own New Game menu, so BoomDroid leaves the choice to that menu.

## The code, in simple terms
- `Mods.BUILD_EXTENSIONS` and `Mods.extensionsFor(family)`: which file types count as a mod. Doom games keep their old list, Build games get the Build list, so a `.grp` doesn't clutter a Doom hub.
- `Mods.inspect`: for a Build game every mod is "loadable", because the "needs UZDoom" checks are about Doom.
- `ModFile.isMap`: tells the editor "this is a level, not a mod".
- `CommandLine.razeContent(mods, startMap)`: turns the chosen mods into Raze switches. Packs go after `-file` in order. Raze can only use one game script and one definition file, so the last `.con` and the last `.def` win, matching "later wins". A start map is added to `-file` (so Raze can see it) and named with `-map`.
- `Profile.startMap`, `look`, `alwaysRun`: three new saved fields with defaults, so old profile files still load.
- `Raze.controls(game, smooth, alwaysRun)`: writes the look and the run setting into the same startup file as the controller layout (Raze only saves settings on a clean quit, so everything is reapplied each launch).
  - Classic = `gl_texture_filter 0` + `hw_useindexedcolortextures true` (sharp pixels, original palette and lighting).
  - Smooth = filter 4 + indexed colour off.
  - Always run off: `cl_autorun false`, and the left-stick click runs while held.
- `Importer`: for a Build game's mods it accepts the Build file types, and refuses a game's own main file ("use Add a game folder").
