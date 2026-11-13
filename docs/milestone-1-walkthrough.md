# Milestone 1 walkthrough: the skeleton launcher

**Goal:** a Kotlin + Jetpack Compose app with one screen: a list of games you can move
through with the D-pad and select with A. No engine yet. It's done when it runs on your
handheld and the controller works without touching the screen.

Why start here? Every later milestone (native code, Chocolate Doom, imports, UZDoom)
plugs into this app. If the plain app builds and runs, any later problem is about the
new layer, not the basics.

## How an Android build fits together

```
settings.gradle.kts      which modules exist, where to download things from
build.gradle.kts         shared plugin versions
gradle/libs.versions.toml  every version number in one place
app/build.gradle.kts     how to build the app module (SDK levels, dependencies)
app/src/main/
  AndroidManifest.xml    what the APK contains and how Android starts it
  java/.../              Kotlin code
  res/                   icons, colours, text, themes
```

Gradle reads the settings file, then the build files, downloads what they ask for,
compiles the Kotlin, packs it with the resources, and writes an APK to
`app/build/outputs/apk/debug/`.

## File by file

### Gradle wrapper: `gradlew`, `gradlew.bat`, `gradle/wrapper/*`
A tiny script plus a jar that downloads the *exact* Gradle version named in
`gradle-wrapper.properties` (8.14.3). **Why:** everyone, including GitHub's build
machines, builds with the same Gradle, so "works on my machine" problems go away.
Always run `./gradlew`, never a globally installed `gradle`.

### `settings.gradle.kts`
Lists the repositories (`google()`, `mavenCentral()`) and the modules (`:app`).
**Why:** Gradle needs to know where libraries come from before it can build anything.
`FAIL_ON_PROJECT_REPOS` stops modules from adding surprise download sources.

### `build.gradle.kts` (root)
Declares the three plugins with `apply false`. **Why:** declaring once at the root makes
every module use the same plugin version. Modules then switch on the ones they need.

### `gradle/libs.versions.toml`
The *version catalog*. Each library is written once with its version, and build files refer
to it as `libs.androidx.core.ktx`. **Why:** when you upgrade Compose, you change one line.
`composeBom` is a "bill of materials": you pick one version and it chooses matching versions
for all Compose libraries, so they never clash.

### `gradle.properties`
Build switches: memory for Gradle, `android.useAndroidX=true` (use the modern libraries),
`nonTransitiveRClass` (smaller, faster resource classes).

### `app/build.gradle.kts`
The app's build recipe.
- `applicationId`: the app's unique ID on a device. Changing it later means a *different*
  app, so pick it once. We use `io.github.itsretropup.boomdroid` since the project lives on GitHub.
- `minSdk = 26`: oldest Android allowed (8.0). Your AYN Thor, Odin and Retroid Pocket Duo are all newer.
- `compileSdk`/`targetSdk = 35`: the Android version we build against and promise to behave on.
- `buildFeatures.compose = true` plus the `kotlin.compose` plugin: turns `@Composable`
  functions into UI code.
- `dependencies`: Compose UI, Material 3 (cards, text styles), and `activity-compose`
  (lets an Activity show Compose).
- Java/Kotlin target 17: the bytecode level the Android Gradle Plugin expects.

### `app/src/main/AndroidManifest.xml`
Android reads this to learn what's in the APK.
- `uses-feature touchscreen required=false`: tells Android (and later, stores) that the app
  works *without* touch. Handhelds are controller-first.
- `isGame="true"` / `appCategory="game"`: lets Android and handheld front-ends file it under games.
- The `<activity>` with the `MAIN` + `LAUNCHER` intent filter is what puts the icon on the home screen.
- `configChanges`: plugging in a controller or rotating normally *destroys and rebuilds*
  the screen. Listing them here tells Android "I'll cope", so focus and state aren't lost.

### `MainActivity.kt`
The entry point. An Activity is one screen; ours just calls `setContent { ... }` to show
Compose UI. `enableEdgeToEdge()` lets the app draw under the system bars, and the Scaffold
in the screen adds padding so nothing hides behind them (Android 15 requires this anyway).

### `data/Game.kt`
- `data class Game`: a plain holder for a title, an ID and the IWAD filename.
- `sealed interface Availability`: exactly two cases, `Bundled` (Freedoom, which we're allowed
  to ship) and `ImportToUnlock` (commercial games, including Heretic and Hexen, which players
  must import). "Sealed" means the compiler knows every case, so a `when` that forgets one
  won't compile.
- `placeholderGames`: a hard-coded list. Milestone 4 replaces it with the real library.

### `ui/theme/Theme.kt`
One dark colour scheme for the whole app. **Why:** consistency, and dark UI is easier on the
eyes and battery on OLED handhelds.

### `ui/GameListScreen.kt` (the interesting one)
- **State:** `var selected by remember { mutableStateOf<Game?>(null) }`. When it changes,
  Compose redraws the status line. That's the core idea of Compose: UI = function of state.
- **`LazyColumn`:** a scrolling list that only builds visible rows and scrolls itself to keep
  the focused row on screen when you press down.
- **Focus is the cursor.** With no touch, the player needs to see where they are:
  - `onFocusChanged { focused = it.isFocused }` records whether this card has focus. It must
    come *before* `clickable` in the modifier chain, because a modifier only sees focus
    changes of the modifiers after it.
  - The focused card gets an orange border and grows 2%.
  - `FocusRequester` + `LaunchedEffect` put focus on the first card when the screen opens.
    Otherwise the first D-pad press would only move focus *into* the list.
- **The A button:** `clickable` already reacts to Enter and the D-pad centre key, but
  handheld A buttons send `BUTTON_A`. The `onKeyEvent` block catches it and calls
  `onSelect` on key *up* (like a normal button). Returning `true` means "handled", so Android
  doesn't also run a fallback action for it.
- **B button:** we don't need code for it. Android already maps B to "back", which closes the app.
- **`@Preview`:** lets Android Studio draw the screen at handheld size without a device.

### `res/` folder
- `values/strings.xml`: user-visible text (the app name), kept out of code so it can be translated.
- `values/colors.xml`, `values/themes.xml`: the dark window background Android shows for the
  instant before Compose draws, which avoids a white flash.
- `mipmap-anydpi-v26/ic_launcher.xml` + `drawable/ic_launcher_foreground.xml`: an adaptive
  icon made from vector shapes. It's original placeholder art (an orange burst); no Doom imagery,
  because "Doom" is a trademark.

### `.github/workflows/build.yml`
On every push and pull request, GitHub builds the app on a clean machine and attaches the APK
to the run (Actions tab → the run → *Artifacts* → `boomdroid-debug-apk`). **Why:** it proves
the project builds from scratch, and gives you an APK to sideload without building yourself.

### `.gitignore`
Keeps build output, Android Studio's per-machine files and signing keys out of git.

## Try it

**On your computer:** open the folder in Android Studio, let it sync, plug in the handheld with
USB debugging on, and press Run.

**Without building:** download the APK from the latest Actions run, copy it to the handheld and
install it (allow "install unknown apps" for your file manager).

**Done when**, on the Thor, Odin and Retroid Pocket Duo:
1. The first card is highlighted as soon as the app opens.
2. D-pad up/down moves the highlight and the list scrolls to follow it.
3. A shows a message at the bottom for the highlighted game.
4. B closes the app.

## Next: milestone 2
Add the NDK, CMake and SDL2, and an `EngineActivity` that draws a colour from C code and
changes it when you press A. That's the first time Kotlin and C talk to each other.
