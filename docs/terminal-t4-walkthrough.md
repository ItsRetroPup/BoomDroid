# T4 walkthrough: bigger logo, bigger console text, 0.11.0-beta.1

T4 finishes the phase. The BOOMDROID logo is 50% bigger everywhere, its sizes now live in one place, the in-game console text is three times bigger, and the version is 0.11.0-beta.1.

## What you get
- **A bigger logo** on all six screens that show it. Home's top bar grows to make room, and the profile cards still fit with their focus outline.
- **Readable console text** in UZDoom and Raze: three times the old size on the Thor.
- **Version 0.11.0-beta.1**, and the README lists this phase (T0 to T4) with links to all five walkthroughs.
- **No debug doors left:** the T1 adb typing command (removed in T2) and the T0 test panel (removed in T3) are both gone.

## The code, in simple terms

### `LogoSize` (new, in `ui/components/TopBar.kt`, next to `BoomLogo()`)
Before, each screen typed its own number (`64.dp`, `52.dp`, `72.dp`...) in five different files, which is how the sizes drifted apart. Now there's one object with a name for every size, and each screen asks for its name, for example `BoomLogo(height = LogoSize.Settings)`. Next time, changing a size is one line.

| Name | Where | Before | Now |
| --- | --- | --- | --- |
| `Home` (bar `HomeBar`) | Home's top bar | 64 dp in a 96 dp bar | 96 dp in a 128 dp bar |
| `Editor` | Profile editor's bar | 52 dp | 76 dp |
| `Settings` | Settings | 72 dp | 108 dp |
| `Loading` | Loading screen | 96 dp | 144 dp |
| `WizardWelcome` / `Wizard` | Setup wizard | 160 / 80 dp | 220 / 120 dp |
| `PAUSE_MENU_UNITS` | In-game pause menu | 56 units | 84 units |

The pause menu is plain Android Views, not Compose, so it measures in its own "design units" rather than dp (see InGameMenu). That's why its size is a plain number.

**Will it stay sharp?** The logo picture is 900 x 347 pixels. On the Thor, 1 dp is about 1.5 pixels, so even the biggest (220 dp on the wizard's welcome page) is about 330 pixels tall, still inside the picture's 347. A close-up of Home's logo on the Thor shows clean edges.

### Console text (`UzDoom.kt`, `Raze.kt`)
Both engines size their console font with a setting called `con_scale`. They turn a value *v* into a scale of (*v* + 1) / 2, but never bigger than fits the screen. The game draws its menus and console on a 1920 x 1080 canvas, which allows up to 3x. Measured on the Thor:

| con_scale | Console text |
| --- | --- |
| 2 | 1x (the tiny text Alex saw) |
| 4 | 2x |
| **6** | **3x** (what BoomDroid now sets) |

How each engine gets it:
- **UZDoom** keeps it in its ini file, both under `[GlobalSettings]` and in each game's `ConsoleVariables` section, so `CONSOLE_TEXT` is written to all of them. It's a matter of taste, like the controller layout, so it's written **once**: `CONTROLS_VERSION` goes from 5 to 6. Anyone who had version 5 gets the bigger text once, and a change made in UZDoom's options afterwards stays.
- **Raze** only saves settings when it quits cleanly, so BoomDroid already re-sends its settings at every launch (`Raze.controls`). `con_scale 6` joins that list.

With the second screen **off**, the keyboard covers the lower 45% of the top screen. The console only comes down to about the middle of the screen, so its last lines and the typing line stay visible above the keys (checked on the Thor).

### The pause menu (`InGameMenu.kt`)
The bigger logo takes 28 more units. With seven buttons (devices with a second screen) everything still fits, thanks to the slimmer buttons from T3. "Quit game" is still on screen.

### Version (`app/build.gradle.kts`)
- `versionName = "0.11.0-beta.1"`: the name players see.
- `versionCode = 111`: the whole number Android uses to decide which build is newer. It follows the project's pattern (0.9 was 109, 0.10 was 110).

### Release build
`./gradlew assembleRelease` signs the APK with the private key described in `keystore.properties`. That file is copied from `BoomDroid-signing` and never committed (it's in `.gitignore`). The APK is signed with the same certificate as 0.10.0-beta.1, so it installs as an update over the earlier betas. It's saved as `BoomDroid-signing/BoomDroid-0.11.0-beta.1.apk`.

## What we found on the Thor (2026-12-01)
| Check | Result |
| --- | --- |
| Home: bigger logo, cards and focus outline not clipped | Yes |
| Logo sharp | Yes (close-up of Home) |
| Settings, profile editor, pause menu | Bigger logo, everything fits |
| Loading screen, setup wizard | Not seen in this test (they show on a fresh install) |
| Console text | 3x in Chex (UZDoom) and Blood (Raze); readable above the keyboard with the second screen off |
| Debug doors | None left (searched the code for the adb command, the receiver and the T0 panel) |
| Unit tests | All 94 pass |
| Release APK | Builds and is signed with the BoomDroid release key |
