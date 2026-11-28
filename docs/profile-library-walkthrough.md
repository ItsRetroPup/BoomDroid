# The profile library (replacing game hubs)

Alex's idea (28 November): instead of a hub per game, **every profile is a card on the home
page**, with its own box art, and is treated like a game of its own. This page explains what
changed and why, file by file.

## What you see

- **Home page**: one row of profile cards, ending in "+ New profile". A starts a profile, X edits it, Start opens Settings. A fresh install has only the "+ New profile" card.
- **Profile wizard**: Game, Engine, Mods, Options, Box art, Name. (Options is the old skill / extra arguments step, which also holds Duplicate and Delete.)
- The hubs and their Saves tab are gone. Saves still live in one folder per profile; the engines have their own load menus.

## The code

| File | What it does now |
| --- | --- |
| `library/Profiles.kt` | Starter profiles are gone. `ProfileBook.migrated()` removes the old Classic and Modern ones once (the file's `version` goes from 1 to 2), so nothing comes back on the next scan. Their saves stay on disk. |
| `library/Art.kt` | `profileFile` is a profile's own cover (`art/profiles/<id>.jpg`). `forProfile` picks it, or falls back to the game's art. |
| `ui/LibraryCards.kt` | `profiles()` turns each profile into a card (name, "Doom II · UZDoom", mods and last played). |
| `ui/HomeScreen.kt` | The old `GamesScreen`, now showing profile cards. |
| `ui/components/Cards.kt` | `CoverCard` gained `onEdit` (the X button). |
| `ui/ProfileEditor.kt` | Two new steps: **Game** (lists the games found; another game starts with no mods, because mods live in one folder per game) and **Box art** (a preview of the card plus the picker). Loose mods can be moved into the game's folder from the Mods step. |
| `ui/BoxArtSection.kt` | The SteamGridDB picker from milestone 6, now saving to a profile's cover file, plus "Use an image from this device" and "Back to the default". |
| `ui/ListRow.kt` | A plain list row, moved out of the deleted `HubScreen.kt`. |
| `ui/BoomDroidApp.kt` | No hub screen: Home goes straight to the wizard. Delete removes a profile's cover; Duplicate copies it. |

## Why a picture is saved as soon as you pick it

A cover is a file, and the picker downloads it straight into `art/profiles/<id>.jpg`. If you
then back out of a **new** profile, `leave()` deletes that file so nothing is left behind.
For an existing profile the file stays, because B means "don't save my other changes", not
"undo the picture".

## Why the cursor memory moved up

`lastCover` (which card the cursor was on) is kept in `BoomDroidApp` above its early
`return`s. In Compose, state remembered *after* a `return` is dropped whenever that return
runs (Settings, the loading screen), so it has to be declared before them.
