# Milestone 1 walkthrough: the app skeleton

Milestone 1 turns the approved "Big Screen" mock-up into a real Android app. There is no game
engine yet: the Home and Games tabs show sample data, and pressing A shows a message saying
which milestone brings that feature. What *is* real is the part every later milestone builds on:
the look, the fonts, the screen scaling, and moving around with a controller.

## What to try on the Thor

1. Open BoomDroid. The cursor starts on the first pinned profile (Brutal Doom).
2. Move left and right with the D-pad or left stick. The banner and the background glow follow
   the cursor.
3. Press **RB** for the Games tab and **LB** to go back. **B** on the Games tab also returns Home.
4. Press **A** or **X** on a card, or **Start** anywhere: a message fades in and out.

## How the pieces fit

```
MainActivity            hides the system bars, starts Compose
└─ BoomDroidTheme       makes the screen exactly 1280 units wide (see "Screen scaling")
   └─ BoomDroidApp      background glow, LB/RB/B/Start, top bar, hint bar, toast
      ├─ HomeScreen     hero banner + row of PinCards
      └─ GamesScreen    hero banner + row of CoverCards
```

## The files, one by one

### Build setup

- **settings.gradle.kts**: the list of modules. Only `:app` for now; each engine gets its own
  module later because each has its own C/C++ build.
- **build.gradle.kts** (root): declares the plugins once so every module uses the same versions.
- **gradle/libs.versions.toml**: every version number in one file. These are the versions that
  already built on your MacBook for the first BoomDroid, so the first build should be smooth.
- **app/build.gradle.kts**: the app module. Worth knowing:
  - `minSdk = 29` means Android 10 or newer. All the target handhelds run newer than that.
  - `versionCode = 100`: Android only installs an update with a *higher* number. The first
    BoomDroid got up to single digits, so 100 is safely above it and installs over it.
  - The shared `debug.keystore` signs every debug build with the same key, so a build from any
    computer installs over the previous one.
  - We use Compose **foundation**, not Material. Material is Google's design system; we would
    spend our time undoing its look. Foundation gives layouts, text, focus and clicks, nothing else.

### Android resources (`app/src/main/res`)

- **AndroidManifest.xml**: tells Android the app has one screen (`MainActivity`), is a game
  (`isGame`), wants landscape, and doesn't *require* a touchscreen or gamepad. No permissions
  yet; storage access arrives with the setup wizard.
- **values/themes.xml** and **colors.xml**: Android shows the theme for the split second before
  Compose draws. Making it the same near-black avoids a white flash.
- **font/**: Inter (five weights) and New Rocker, bundled so they work offline.
- **drawable/ic_launcher_*.xml** and **mipmap-anydpi-v26/ic_launcher.xml**: the "BD" app icon,
  kept from the first BoomDroid. `tools/make_icon.py` regenerates it from the font.

### Kotlin (`app/src/main/java/io/github/itsretropup/boomdroid`)

- **MainActivity.kt**: the entry point. It hides the status and navigation bars (like a
  console) and calls `setContent`, which hands drawing over to Compose.
- **ui/theme/Theme.kt**: screen scaling, explained below.
- **ui/theme/Colors.kt** and **Fonts.kt**: every colour and font in one place, so a change
  happens once.
- **ui/components/BoomText.kt**: every piece of text goes through this, with our defaults.
- **ui/components/Focus.kt**: controller support, explained below.
- **ui/components/TopBar.kt**: logo, tab pill, clock and battery.
- **ui/components/Hero.kt**: the big banner. It always describes the card under the cursor.
- **ui/components/Cards.kt**: `CoverCard` (portrait 2:3 box art) and `PinCard` (landscape 16:9).
  The focused card grows and fades in its outline over 160 ms, with no bounce.
- **ui/components/HintBar.kt**: the button hints at the bottom. Each screen passes its own list.
- **ui/components/Toast.kt**: the message that fades in and out by itself.
- **ui/Tab.kt**: the two tabs as an `enum`, with `next()` and `previous()` for RB and LB.
- **ui/SampleData.kt**: pretend games and profiles. Milestone 4's scan replaces the games list
  and milestone 5's profiles replace the pins, using the same shapes so the screens don't change.
- **ui/HomeScreen.kt** and **ui/GamesScreen.kt**: one tab each.
- **ui/BoomDroidApp.kt**: puts it all together.

### Tests (`app/src/test`)

- **TabTest.kt** checks that LB and RB stop at the ends instead of wrapping round.
- **PinnedProfileTest.kt** checks the "UZDoom · 2 mods" line.

Run them with `./gradlew testDebugUnitTest`. They run on the computer in a few seconds.

## Three ideas worth understanding

### 1. Screen scaling

Android measures layouts in **dp** ("density-independent pixels"), and how many dp a screen
has depends on the device's settings. The Thor's 1920 x 1080 screen could be 640 dp or 960 dp
wide, so a card "150 dp wide" could look huge or tiny.

`BoomDroidTheme` fixes this by measuring the real screen in pixels and telling Compose that
1 dp = (screen width in pixels / 1280). On the Thor that is 1920 / 1280 = 1.5 pixels. Now every
number in the code means the same thing it meant in the 1280 x 720 mock-up, on any handheld.

### 2. Focus, or "where is the cursor?"

Compose tracks one focused item. The D-pad moves focus to the nearest item in that direction
by itself. We add three things in `Focus.kt`:

- `selectable()` makes a card focusable and reports when the cursor arrives, so the card can
  draw its outline and the hero can update.
- It handles the **A** button. Compose already reacts to Enter and D-pad centre, but handheld
  A buttons send their own key code, `BUTTON_A`, so we catch it ourselves.
- `FocusOnStart` puts the cursor on the first card when a tab opens. On real handhelds one
  request is often ignored while the app is still starting (we learned this on the Duo), so it
  waits for the window to be ready and retries for up to three seconds.

### 3. Buttons that work everywhere

LB, RB, B and Start do the same thing whichever card is focused, so they are handled once in
`BoomDroidApp` with `onPreviewKeyEvent`. "Preview" means it sees the key press *before* the
focused card does, and returning `true` stops the card from also getting it.

## What's next

Milestone 2 adds the first engine: Chocolate Doom starting Freedoom from a test button, then
UZDoom the same way.
