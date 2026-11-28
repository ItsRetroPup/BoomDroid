# Milestone 6 walkthrough: box art and calm sounds

The covers now show real box art, and the launcher makes a soft sound as you move around.
(The Home tab and pinning went in milestone 5, so this milestone is the covers and the polish.)

## What to try on the Thor

1. **Freedoom 1 and 2** now have covers, made by BoomDroid.
2. **Your own images**: copy `doom2.png` (or `.jpg`, `.webp`) into `BoomDroid/art`. The name is the game's
   folder name: `doom`, `doom2`, `tnt`, `plutonia`, `freedoom1`, `freedoom2`. Rescan by leaving
   and returning to BoomDroid. A cover is 2:3, like 600 x 900.
3. **SteamGridDB** (optional): make a free account at steamgriddb.com, copy your API key
   (Preferences, then API), and in BoomDroid press Start, go to **SteamGridDB key**, press A and
   type it. Then **Get box art now**. Covers for games without art are saved in `art/steamgriddb`.
   With a key set, BoomDroid also fetches them by itself when it finds a game that has none.
4. **Menu sounds**: a soft tick as the cursor moves, a warmer note on A. Settings has the off switch.

## The pieces

### Box art (library/Art.kt, SteamGridDb.kt)
- **Art.find** picks the first that exists: your own image in `art/`, then a fetched cover in
  `art/steamgriddb/`, then the bundled art (Freedoom only), else none (the name card).
  Your own image comes first so you can always override a wrong or ugly download.
- **Art.decode** reads a picture at about the size it is shown. `inSampleSize = 2` means "read every
  second pixel", so a 600 x 900 cover doesn't fill memory for a 160 dp card.
- **SteamGridDb** asks the site two questions per game (which game is "DOOM II"?, what covers
  does it have?) with your key in an `Authorization: Bearer` header, then downloads the first cover.
  It uses Android's built-in `HttpURLConnection`: a handful of small requests doesn't need an
  HTTP library. The download is written to `.partial` and renamed, so a dropped connection
  never leaves half a picture. INTERNET permission was added for this, and nothing else uses it.
- Bundled Freedoom art is drawn by `tools/make_cover_art.py` (Freedoom has no official box art).

### Showing it (ui/components/BoxArt.kt)
- **BoxArt** shows the picture, or the name card in the game's colours. While the picture is
  still being read it shows only the gradient, so the name doesn't flash and vanish.
  `produceState` decodes on a background thread and gives the result back as state.

### Sounds (ui/UiSounds.kt)
- **SoundPool** is Android's player for short effects: loaded once, played instantly.
  The two sounds are plain generated tones (`res/raw`), short and low, with a fade in and out
  so there's no click. The cursor tick is rate limited (holding the D-pad would buzz) and
  hushed while a screen opens (the cursor landing on the first item isn't your doing).
- It hooks into one place, `Modifier.selectable`, so every screen gets it.
