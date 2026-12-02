# F1 walkthrough: Console everywhere, button mapping per profile, a smaller UZDoom menu

F1 is a follow-up to the terminal phase (0.11.0-beta.1), from Alex's notes:
- **Console everywhere:** "Cheat codes" is now called **Console** in every engine.
- **Buttons per profile:** every profile can choose which controller button does what, starting from a cleaned-up default layout where no action has two buttons.
- **A smaller UZDoom main menu:** it was a bit cut off on the Thor. Each UZDoom profile now keeps its own settings, so "Reset display settings" only touches that profile.

## What you get
- **Console** in the pause menu and on the second-screen dashboard, for Chocolate Doom too, where it's still where you type cheat codes.
- **A new Buttons step** in the profile editor, after Options: Game, Engine, Mods, Options, **Buttons**, Box art, Name. Its pill says "Buttons: 2 changed" when you've changed something.
  - One row per action, with its button as a chip on the right ([RT]).
  - **A** on a row opens "Press a button for Fire" with a 5-second countdown; press any button, trigger, D-pad direction or stick click. **Select** cancels.
  - If that button already did something else, the two **swap**, and a toast says so: "Crouch moved to A".
  - **X** on a row clears it (no button).
  - **Reset buttons to defaults** asks for a second A.
- **A new default layout**, one button per action. RT still fires, but A no longer fires too:

| Button | UZDoom | Raze (Build games) | Chocolate Doom |
| --- | --- | --- | --- |
| RT | Fire | Fire | Fire |
| LT | Run (hold) | Quick kick / Alt fire | Run (hold) |
| A | Use / open | Use / open | Use / open |
| B | Crouch | Crouch | — |
| X | Jump | Jump | — |
| Y | Automap | Map | Automap |
| LB / RB | Weapons | Weapons | Weapons |
| D-pad left / right | Inventory | Inventory | — |
| D-pad down | Use item | Turn around | — |
| D-pad up | — | Use item | — |
| Left stick click | Run on / off | Run (hold), only with Always run off | — |
| Right stick click | — | Centre view | — |
| Start | Game menu | Game menu | Game menu |
| Select | BoomDroid menu | BoomDroid menu | BoomDroid menu |

  "—" means free: you can map something there in the Buttons step. Start and Select can't be changed.
- **The Controls lists follow your layout:** the pause menu's Controls panel, the dashboard's Controls tab and the touch buttons' labels all show what your buttons really do.
- **A smaller UZDoom main menu** (New Game, Options...), so the whole of it fits.
- **Reset display settings** in a UZDoom profile's Options: puts back BoomDroid's console text size and main-menu size, for that profile only.

## The code, in simple terms

### `engine/ButtonMap.kt` (new, plain Kotlin, unit tested)
The heart of the feature, with no Android code in it.
- **`PadButton`:** the 14 buttons you can map. Start and Select aren't in it, so they can never be mapped.
- **`PadAction`:** what a button can do (Fire, Use / open, Jump...). `actions(engine)` lists the ones each engine has: Chocolate Doom, the 1993 game, has no jump, crouch or inventory.
- **`defaults(engine, alwaysRun)`:** the table above.
- **What a profile saves:** only what you changed, as `{"FIRE": "LT"}`, with `""` for "no button". `effective()` puts those changes on top of the defaults. So if the defaults ever improve, a profile still picks up everything it didn't change.
- **`assign()`:** gives an action a new button. If another action had that button, it takes the old one. That's the swap, and it's why no button can end up doing two things.
- **`clear()`:** removes an action's button.
- **`uzdoomBindings()`, `razeCommands()`, `chocolateSettings()`:** turn a layout into what each engine reads (next section).

`ButtonMapTest` checks, among other things, that no default puts two actions on one button, that swapping works, and that putting a default back forgets the change.

### Giving each engine the layout, at every launch
The Buttons step is the one place to change buttons, so BoomDroid writes the profile's layout each time a game starts. (A change made in the game's own controls menu is replaced next time; the Buttons screen says so.)
- **UZDoom:** writes every pad button into each game's `[...Bindings]` section of the profile's settings file. A button with nothing gets an empty value: when UZDoom loads a Bindings section it first unbinds everything, so an empty line means "unbound".
- **Raze:** adds `bind pad_a +Open`-style lines to the commands it already runs at every launch. Every button without an action gets `unbind`, so Raze's own defaults can't add a second action (like the old use-item on both D-pad up and down).
- **Chocolate Doom:** works in two steps. Each action has a fixed "virtual button" number (fire is 0, use is 1...), and `joystick_physical_buttonN` says which real button that number is. BoomDroid writes those into `default.cfg` and `chocolate-doom.cfg`.

### Chocolate Doom's menus (`boomdroid_input.c`)
In Chocolate Doom's menus, the fire button confirms and the use button goes back. With the new layout, A is "use", so A would have meant "back", which is confusing.

Our existing hook on the menu (`M_Responder`, wrapped by the linker, so no game code changes) now rewrites the controller event while a menu is open:
- A (or the fire button) confirms;
- only B goes back.

The old "A fires too" trick is gone: A does exactly what your layout says.

### `ui/PadCapture.kt` (new) and `MainActivity.kt`
The "Press a button" panel has to catch any button. The triggers and the Thor's D-pad (a "hat") arrive as movement, not key presses, so Compose never sees them as buttons.
- **First look:** while the panel waits, `MainActivity` hands every key press and movement to `PadCapture` before anything else.
- **Catching:** it catches the first button and swallows that button's "let go", so the A you just mapped doesn't also press the row behind the panel.
- **Select:** cancels.

### `ui/ButtonsStep.kt` (new) and `ProfileEditor.kt`
The Buttons step draws the rows and the panel, and hands your presses to `ButtonMap`. As with every step, nothing is saved until you save the profile (Start). `ProfileEditor` adds the step between Options and Box art, the "N changed" pill, and the hints (A Change, X No button).

### `Controls.kt`, `EngineActivity.kt`, `Play.kt`
The Controls rows and touch labels are now built from the layout. Neighbouring pairs share a row, like "LB / RB · Weapons" and "D-pad left / right · Inventory". The launcher passes the layout to the game screen with the game's Intent (`withButtons`).

### UZDoom: one settings file per profile, and a smaller main menu (`UzDoom.kt`)
- **Own file:** each profile now has `configs/uzdoom/profiles/<id>.ini`.
  - The first time a profile starts after this update, it gets a **copy** of the old shared `uzdoom.ini`, with everything you'd changed, and uses its own copy from then on. The shared file isn't changed or deleted.
  - Which one-off defaults it already had is copied too (`<id>.version`), so nothing is applied twice.
- **Smaller main menu:** UZDoom normally stretches the main menu's 320 x 200 layout to fill the screen, about 4.5x on the Thor. Setting `m_cleanscale` draws it at UZDoom's "clean" scale instead, 3x at 1920 x 1080. That's about two thirds of the size, so the whole menu fits. It's a one-off default (version 7): if you change it in UZDoom's options, your choice stays.
- **`resetDisplay()`:** writes BoomDroid's console text size (`con_scale 6`) and menu scale back into that profile's file only.

## What we found on the Thor (2026-12-01)
| Check | Result |
| --- | --- |
| UZDoom main menu (Chex) | About two thirds of its old size, all of it on screen |
| Settings move to a per-profile file | Chex's own file kept your uiscale 5 and 3 and con_scale 6, gained m_cleanscale=true; the shared uzdoom.ini was untouched |
| UZDoom reads the new buttons | Its console: pad_a +use, rtrigger +attack, pad_b +crouch, pad_x +jump, ltrigger +speed, lthumb toggle cl_run, dpadup nothing, dpaddown invuse |
| Pause menu Controls panel | Lists the new layout |
| Buttons step | Panel with countdown; A on Fire swapped with Use ("Use / open moved to RT", "2 changed"); X cleared Jump; Select cancelled; reset asked twice and restored the defaults |
| Reset display settings | Put m_cleanscale back in Chex's file only |
| Raze (Blood) | Its startup commands: A +Open, B +Crouch, X +Jump, Y map, LT +Alt_Fire, RT +Fire, D-pad up invuse, D-pad down turnaround, left stick click unbound (always run on), right stick click centerview |
| Chocolate Doom (Doom) | fire = RT (22), use = A (0), run = LT (21), menu = Start (6), automap = Y (3), weapons = LB / RB (9 / 10) |
| Step pills | All seven fit with "Buttons: 2 changed" showing |

The real controller can't be driven over adb: the pad checks (each button in game, rebinding with triggers and the D-pad, A and B in Chocolate Doom's menus) were done by hand by Alex.
