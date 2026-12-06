# Quake in BoomDroid: Q2 to Q5, explained simply

This follows on from `vkquake-q1-walkthrough.md` (getting vkQuake to build and boot).

## Q2: Quake as a game in the library
- `library/QuakeGames.kt` recognises a Quake folder by `id1/pak0.pak`. If `pak1.pak` is beside it, it's the full game; otherwise it's the shareware. `QuakeEX.kpf` means the 2021 edition. `hipnotic/`, `rogue/`, `dopa/` and `mg1/` are the add-ons.
- Folder import copies the folder *above* `id1/`, because vkQuake's `-basedir` wants that folder.
- Each profile gets its own `-userdir`, so saves and settings never mix between profiles.

## Q3: the Mods step (pick one)
- A Quake mod is a folder beside `id1/` (for example `ad/` for Arcane Dimensions). Quake can only play one at a time, so this step is a pick-one list instead of Doom's ordered list.
- The right column picks a start map from the mod's loose `maps/*.bsp` files.
- The shareware refuses every mod ("You must have the registered version"), so mods are dimmed for shareware profiles.

## Q4: buttons, console and options
- **The shareware ignores `+commands` on the command line.** That's why BoomDroid writes the profile's buttons and options into `boomdroid.cfg`, and puts `exec boomdroid.cfg` at the top of Quake's own `autoexec.cfg`. Anything you add to `autoexec.cfg` yourself is kept.
- Each pad button is unbound first, then bound to the profile's action (`bind RTRIGGER "+attack"`), so no button ends up doing two things.
- `compat/boomdroid_console.c` tells the Kotlin side when Quake's console is open (Quake's `key_dest`), so the keyboard hides when the console closes.
- **The 5 second freeze:** pausing for BoomDroid's menu made SDL send "the window changed size" without a real change, and vkQuake rebuilt everything. `compat/boomdroid_events.c` drops those. After the app comes back from the background, it holds size changes back until vkQuake has rebuilt its screen, which fixed an error on Home-and-back.
- **The pipeline cache:** vkQuake rebuilt about 300 GPU "recipes" (pipelines) from scratch every start. `compat/boomdroid_pipelines.c` keeps them in a cache file, so a start went from 4.5 s to about 0.3 s.

All of these use the linker's `--wrap` trick: vkQuake's call to, say, `SDL_PollEvent` lands in our `__wrap_SDL_PollEvent` first. Nothing in `third_party/` is changed.

## Q5: music and LibreQuake
- vkQuake plays music through libvorbisfile. Instead of adding that library, `compat/boomdroid_vorbisfile.c` answers the same functions using stb_vorbis, a one-file decoder that SDL_mixer already ships.
- The shareware can't play music at all (it won't open loose files in subfolders).
- LibreQuake lite (0.09-beta) is downloaded by the build like Freedoom (checked by SHA-256), copied to `iwads/LibreQuake/` on first start, and marked with a `.boomdroid-librequake` stamp so it isn't mistaken for full Quake. It has its own "Show LibreQuake" switch in Settings.
