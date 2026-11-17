# UI streamlining walkthrough

This pass came from a design review with [Impeccable](https://github.com/pbakaus/impeccable), a set of design rules for catching generic or cluttered UI. The question behind every change: **how many button presses does each job take on a handheld?**

## 1. The button bar (`ui/ButtonBar.kt`, new)

Console menus (Steam Big Picture, ES-DE) show a row of button hints along the bottom: `(A) Play (X) Edit (Y) Pin (B) Back`. BoomDroid now does the same. Before, the header always said "A select B back" and the bottom line showed the same tip on every visit, so people stopped reading either.

- `PadButton` is the list of buttons the bar can show, each with its colour.
- `PadAction` is "what this button does here": a label and a function to run.
- `HintBoard` holds what the bar shows, in two parts. `focused` is set by whatever is under the cursor, and `screen` is set by the current screen (Start for Settings, B for Back). Both are Compose state, so changing them redraws the bar.
- Messages ("Pinned Brutal Doom") show on the left and fade after a few seconds. Longer messages stay up longer (`BoomDroidApp`'s `LaunchedEffect`).
- You can tap a hint, which does the same as pressing that button, so touch players can reach X and Y too.

**Why a CompositionLocal (`LocalHints`)?** Every card would otherwise need a `hints` parameter passed through every screen. A CompositionLocal hands one value down to everything inside it.

## 2. One stop per row (`Components.kt` `selectable`)

`selectable` (the code every card uses for focus and the A button) takes two new things:

- `actionLabel`: what A does ("Play", "Open"), for the bar.
- `extra`: what X and Y do, for example `mapOf(PadButton.X to PadAction("Edit") { ... })`.

When the item gains focus, it writes its buttons to the board. When it loses focus, it clears them, but only if they are still its own (the `owner` check in `HintBoard.clear`). The `onKeyEvent` now also handles X and Y.

So on a game's page, each profile is one card. A plays it, X edits it, Y pins or unpins it. Before, each row was a card plus an Edit button plus a Pin button, so you had three stops per profile.

**Touch:** a long press on a card moves the cursor onto it without selecting it, so a touch player can then tap X or Y in the bar.

## 3. The load order (`ProfileScreen.kt` `ModRow`)

Each mod is one stop. A picks it up (the row says MOVING), then Up and Down move it, and A or B puts it down. X removes it. `onPreviewKeyEvent` sees a key *before* Compose uses it to move the cursor, so while a mod is picked up we take Up and Down for ourselves and return `true` ("handled").

## 4. Home shows only your games (`HomeScreen.kt`, `AddGamesScreen.kt`)

Games you don't have used to sit on the home page as dimmed "locked" tiles, about a dozen of them on a fresh install. Now `HomeScreen` filters them out, and an **Add games** tile at the end of the last row opens `AddGamesScreen`. That screen has Import files at the top and a list of every game you can still add, with how to add each. Settings is the gear at the top of the home page, or the Start button from any screen.

## 5. A game's page has a banner (`GameScreen.kt` `GameBanner`)

The game's picture runs across the top with its name over it, fading into the page. The usual header is hidden on this screen so the name isn't shown twice.

## 6. Calmer looks

- **Cursor** (`highlight`): it still grows, glows and tints, but no longer bounces past its size or pulses forever. Impeccable flags endless pulsing because it keeps pulling your eye back to the cursor.
- **No more fire-gradient text**: screen titles and tile names are solid white with a soft shadow, which reads better over box art. The fire now lives only in the logo artwork (section 7).
- **Badges** only carry news: Free, Pinned, Locked, On/Off. "PLAY", "READY", "PICK" and "GO" are gone, because the bar now says what A does.
- **Grey** is a step lighter (`9A918A`), so small grey text passes the 4.5:1 contrast rule.

## 7. Alex's new logos (`branding/`, `tools/make_logo_assets.py`)

- `branding/` holds the original artwork at full size: `boomdroid-logo.png` (the wordmark) and `bd-logo.png` (the BD monogram).
- `tools/make_logo_assets.py` makes the smaller copies the app uses, in `res/drawable-nodpi/`. If you change the artwork, run the script again instead of resizing by hand.
- **Home page and welcome screen:** `BoomLogo` in `Components.kt` draws the wordmark as a picture. It replaces the "BoomDroid" text in the Doom-style font, and the old fire-gradient code (`fireBrush`) is gone because the artwork carries the fire now.
- **App icon:** `mipmap-anydpi-v26/ic_launcher.xml` is an *adaptive icon*. Launchers cut it into their own shape, so the BD letters sit in the middle 66 of its 108 dp, where every shape shows them. The background layer is black to match the artwork. `ic_launcher_monochrome.png` is the one-colour version Android 13+ tints to match the wallpaper (a "themed icon"). The old vector icon and `tools/make_icon.py` are removed.
