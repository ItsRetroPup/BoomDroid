# R4 walkthrough: one controller layout for every Build game

## The idea
Every Build game gets the same buttons, so you learn them once.

| Button | Does |
|---|---|
| A or RT | Fire |
| LT | Second attack: Quick kick (Duke, Redneck, NAM, WWII GI) or Alt fire (Blood, Shadow Warrior, PowerSlave) |
| B | Use / open |
| X | Jump |
| Right stick click | Crouch |
| Y | Map |
| LB / RB | Previous / next weapon |
| D-pad left / right | Previous / next inventory item |
| D-pad up | Use the selected item |
| Left stick / right stick | Move / turn and look |
| Start | Game menu |
| Select + Start | BoomDroid's in-game menu |

## What changed in the code and why
- `Raze.controls(game)` (was a fixed list `CONTROLS`): a function, because LT's job depends on the game. It writes the commands to a small file that Raze runs with `-exec` on every launch (Raze only saves bindings on a clean quit, so we reapply them each time).
- `cl_autorun true` + `cl_runmode true`: this is Raze's "always run" setting. With only `cl_autorun`, holding the run button would *slow you down*, so we turn on the modern mode where running is simply always on. That frees the left trigger for the second attack.
- `Controls.secondAttack(game)`: one small pure-Kotlin place that decides "Quick kick" or "Alt fire". The same answer feeds the real binding, the Controls panel and the touch-button labels, so they can't disagree.
- `EngineActivity` now receives the game's name in the intent, so its Controls panel and touch labels can describe the Build layout.
- Tests: `ControlsTest` checks the second-attack choice and that the Build layout has no run button.
