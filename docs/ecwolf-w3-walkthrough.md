# Wolfenstein milestone W3: controls, options, mods, licence, beta

Goal: Wolfenstein plays the BoomDroid way on the Thor, and the app goes out as 0.12.0-beta.1.
Plan: https://claude.ai/artifact/1UbtuZgqvesM71Aw2z7M8H

## What was added, and why

| Piece | What it is | Why it's needed |
|---|---|---|
| `EcWolf.buttonSettings` | Writes the profile's Buttons step into `ecwolf.cfg` as `Joystick_Attack = 43;` and so on, every start | ECWolf had its own layout that never used the triggers. It counts a trigger as a stick ("axis"): pulling LT is 41 and RT is 43 (32 + 2 x axis number + 1). Buttons count from 0 in SDL's order (A 0, B 1... LB 9, RB 10). Strafe is switched off because Y is the map here. |
| `Keyboard_Automap = 9` | Tab opens the automap | The bottom screen's Map button presses Tab. ECWolf numbers keys the old SDL 1 way, where Tab is 9. Its own use of Tab (show the status bar) moves off it. |
| `DashboardButtons.quickSaveKey` | F8 for ECWolf, F6 for the others | Wolfenstein 3D (1992) came before Doom's keys: its F6 is the controls menu and F8 is quick save. The first quick save asks for a slot; after that, "Save over...?" takes A for yes, B for no. |
| Save folders | `saves/ecwolf/wolf3d-shareware-<id>` | Every Wolfenstein game is found by a file called VSWAP, so naming the folder after the file (as Doom does with DOOM2) gave "VSWAP-..." for all of them. |
| Options step | Start on skill (Wolfenstein's four), Screen, Always run | Skill passes `--skill N --tedlevel MAP01` (ECWolf only skips the title screen when given a level too). Screen writes `ViewSize`: 20 is the classic status bar (Alex's pick), 21 full screen with a small HUD. ECWolf's own default, 19, left a border round the view. |
| Mods | PK3, PK7, ZIP and WAD | Same as UZDoom minus DeHackEd patches, which only change Doom. |
| Licences | ECWolf in NOTICES.txt | Built as its GPL edition (GPLv2+), so the non-commercial MAME music code isn't included; DOSBox's OPL emulator is used instead. |
| Version | 0.12.0-beta.1 (code 120) | The Wolfenstein beta. |

## Checked by tests

`EcWolfTest` (buttons, triggers, skill, screen, settings file), `DashboardButtonsTest` (F8),
`ProfilesTest` (Wolfenstein save folder name), `WolfGamesTest`.
