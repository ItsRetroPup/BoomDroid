# Walkthrough: Build game artwork and the "How to add games" guide

**Goal:** give the Build games pictures on their tiles, and tell players which files each game
needs and where to put them.

## Artwork: why SteamGridDB, and how

The Doom games' tiles show the game's own title screen, read out of the WAD (`TitleArt.kt`).
The Build games keep theirs in a different way (numbered "tiles" in ART files, inside GRP or RFF
archives, different for each game), so their tiles were plain colour. Alex chose to fill them from
SteamGridDB automatically.

### `library/ArtLoader.kt`: a fourth place to look

`load()` tries, in order: your picture in `art/`, the game's title screen, then **`autoArt()`**,
then nothing. `autoArt()`:

1. Only runs for an imported game, and only if you've saved a SteamGridDB key in Settings.
2. Searches SteamGridDB for the game's name (`searchName`), takes the first match its moderators
   marked "verified" (or else the first match), and downloads its top **wide** picture (the
   shape closest to our tiles).
3. Saves it as `art/<game>.png` with the same `save()` the artwork picker uses. From then on it's
   just "your picture": change or remove it from the game's page.
4. Writes the game's name to `steamgriddb_auto_tried`, so it tries **once per game**. Why? So a
   picture you remove stays removed, and a game SteamGridDB doesn't know isn't searched for on
   every start.

Two details:

- **Network trouble isn't "tried".** If the download fails with an `IOException` (no internet,
  or SteamGridDB refused the key), the game goes in `autoFailed`, a list that lasts only until the
  app restarts, so it's tried again next time.
- **`autoBusy`** stops two downloads of the same game at once: a game can be on two tiles (the
  list and a pinned profile), and both ask for their picture at the same moment. A
  `ConcurrentHashMap.newKeySet()` is a set that many threads can use safely at once, and `add()`
  returns false if the game was already in it.

### `library/ArtSearch.kt`

`searchName()` moved here from `ui/GameArt.kt`, because `ArtLoader` (in `library`) now needs it,
and `library` code shouldn't depend on `ui` code.

### `gameArtName`: Rides Again's own name

A game's picture is `art/<main file name>`. Redneck Rampage and Rides Again both have
`REDNECK.GRP`, so they'd have shared one picture. Rides Again now uses `RIDESAGAIN`.

## The guide

### `library/ImportGuide.kt`

One entry per game: the files to copy, where to find them in a GOG or Steam copy, and where they
go. It's plain Kotlin, so `ImportGuideTest` can check on a PC that every game you can add has an
entry, and that each entry names the game's main file (so a typo can't slip in).

### `ui/GuideScreen.kt` and the home page

A new screen, **How to add games**, with a card per game under the same Doom / Build headings as
the game list. Why cards for text? Plain text can't take focus, so a controller couldn't scroll
down it; cards can, one game at a time. `ListCard` got a `subtitleLines` setting so a card can
show several lines instead of two.

The home page's bottom row now has three cards: Import files, **How to add games**, Settings.
Pressing a locked Blood also points to the guide.

### `docs/importing-games.md`

The same guide for people reading on GitHub, linked from the README. When a game's files change,
update both.

## Second round: smarter searches (after testing on the Duo)

On the Duo, 14 of 16 Build games got art, but WWII GI and Platoon Leader got none, and add-ons
(Route 66, Wanton Destruction, Twin Dragon) got their main game's picture. Why: we searched once
by one name and took the first verified result, and SteamGridDB's search usually lists the main
game first.

- **`artQueries(game)`** (in `ArtSearch.kt`) gives several searches to try in order: other
  spellings ("World War II GI", "WWII GI"...), and for an add-on, its own names first, then its
  main game's (so it still gets *a* picture if SteamGridDB has none of its own).
- **`pickMatch`** only accepts a result whose name contains the search term (ignoring capitals and
  punctuation) for a "strict" search, so "Wanton Destruction" no longer settles for "Shadow
  Warrior". A main game's last search still takes SteamGridDB's best guess.
- If a match has no wide picture, we take a box-shaped one, then a banner.
- **`retryOldAutoArt()`** runs once: an add-on picture that's byte for byte the same file as its
  main game's (so it's the first version's copy, not one you chose) is removed, and the old
  "already tried" list (`steamgriddb_auto_tried`) is replaced by `steamgriddb_auto_tried_v2`, so
  those games are looked up again.

`ArtSearchTest` checks these with made-up search results.
