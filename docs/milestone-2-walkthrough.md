# Milestone 2 walkthrough: native "hello" (NDK, CMake, SDL2)

**Goal:** the launcher starts a small C program that fills the screen with a colour.
Pressing A changes the colour, B goes back to the game list. It's done when that works
on your Thor, Odin and Retroid Pocket Duo.

Why a toy first? Every Doom engine is C or C++. Getting C code to build, load and draw
on Android involves four new tools at once (the NDK, CMake, SDL2 and JNI). If we did that
together with Chocolate Doom in milestone 3, a failure could be in any of them. With one
small C file, anything that breaks is the plumbing, and the plumbing is all we're testing.

## The big picture

```
 Launcher process                         ":engine" process
 ─────────────────                        ──────────────────────────────────────────
 MainActivity (Kotlin, Compose)           EngineActivity  (Kotlin, extends SDLActivity)
   press A on a game                        │  getLibraries() -> load libSDL2.so, libboomhello.so
   startActivity(intent with args) ───────► │  getArguments() -> ["-game", "freedoom1", ...]
                                            ▼
                                          SDL's Java code ──JNI──► SDL's C code (libSDL2.so)
                                                                     │ calls main(argc, argv)
                                                                     ▼
                                                                   hello.c (libboomhello.so)
                                                                     draws, reads buttons,
                                                                     returns when you press B
```

Three words you'll see a lot:

- **NDK** (Native Development Kit): Google's compilers that turn C/C++ into `.so` files
  (shared libraries, the Linux/Android version of a Windows `.dll`) for Android CPUs.
- **CMake**: a build tool for C/C++. It reads `CMakeLists.txt` and works out which files
  to compile and link. Gradle runs it for us.
- **SDL2**: a library that hides each platform's differences. Our C code says "make a window",
  "what buttons were pressed?" and SDL does the Android-specific work. Chocolate Doom and
  UZDoom both already use SDL2, which is why we learn it now.

## How Kotlin and C talk (JNI)

Kotlin runs on the Android runtime; C runs directly on the CPU. **JNI** (Java Native
Interface) is the bridge: a Kotlin/Java function marked `external`/`native` has no body,
and the runtime looks for a C function with a matching special name in a loaded `.so`.

You can see a real one in SDL: `SDLActivity.java` declares

```java
public static native int nativeRunMain(String library, String function, Object arguments);
```

and `third_party/SDL/src/core/android/SDL_android.c` implements it as
`Java_org_libsdl_app_SDLActivity_nativeRunMain(...)` (package + class + method name glued
together; SDL builds that name with a macro). That C function loads our library, finds
the function called `SDL_main` and calls it with the arguments.

So we don't write JNI by hand yet. SDL already did it, and we only answer two questions
in Kotlin: *which library?* and *which arguments?* We'll write our own JNI functions later
when the launcher needs something SDL doesn't provide.

## File by file

### `third_party/SDL` and `.gitmodules` (new)
SDL2 version 2.32.10, added as a **git submodule**: a pointer from our repo to a fixed
commit of SDL's own repository. **Why:** we get SDL's real source without copying ~2,000
files into our history, and upgrading is "move the pointer to a newer tag".
The catch: a plain `git clone` leaves the folder empty. Use
`git clone --recurse-submodules`, or run `git submodule update --init` once.
Milestone 3 adds Chocolate Doom (and SDL_mixer, SDL_net) the same way.

### `app/src/main/cpp/CMakeLists.txt` (new)
The C build recipe.
- `add_subdirectory(.../third_party/SDL ...)` runs SDL's own CMake build inside ours,
  producing `libSDL2.so`. The `SDL_SHARED ON / SDL_STATIC OFF / SDL_TEST OFF` lines
  switch off what we don't need, which makes the build faster.
- `add_library(boomhello SHARED hello.c)` compiles our C file into `libboomhello.so`.
- `target_link_libraries(boomhello PRIVATE SDL2::SDL2)` gives our code SDL's headers and
  records that `libboomhello.so` needs `libSDL2.so`.
- `-Wall -Wextra` turns on compiler warnings: free bug-spotting.

### `app/src/main/cpp/hello.c` (new)
The program itself. Read it top to bottom; it's commented line by line. The key ideas:
- **`#include "SDL.h"` renames `main`.** On Android, SDL's header turns our `main()` into
  `SDL_main()`, which is the name SDL's Java side looks for. So you write a normal C
  `main(argc, argv)`, just like a desktop program, and Chocolate Doom's own `main()` will
  work the same way.
- **Arguments.** `read_start_colour()` scans `argv` for `-startcolour N`. That's how
  engines read options such as `-iwad freedoom1.wad -file mod.wad`.
  `SDL_Log` prints each argument to logcat, so you can check what C received.
- **Setup:** `SDL_Init` → `SDL_CreateWindow` → `SDL_CreateRenderer`. Each can fail, so each
  result is checked and the error is logged with `SDL_GetError()`. A silent failure in C
  usually means a crash with no clue why.
- **Controllers must be opened.** SDL announces each controller with
  `SDL_CONTROLLERDEVICEADDED` (the built-in pad appears at startup). Until we call
  `SDL_GameControllerOpen`, SDL doesn't send its button events.
- **The game loop:** `while (running) { read input; draw; present; }`. Every engine has one.
  `SDL_RENDERER_PRESENTVSYNC` makes `SDL_RenderPresent` wait for the screen refresh, so the
  loop runs at 60 frames a second instead of burning battery as fast as it can.
- **The pulsing white square** grows and shrinks once a second using `SDL_GetTicks()`
  (milliseconds since start). If it stops moving, the loop has frozen.
- **Input:** A (`SDL_CONTROLLER_BUTTON_A`), a screen tap, Enter or Space → next colour.
  B, Escape or Android Back → `running = 0`.
- **Cleanup and `return 0`:** we free what we created in reverse order. When `main()`
  returns, SDLActivity closes the screen and you're back in the launcher.

One thing to know about A and B: SDL uses *position* names, so "A" means the bottom face
button. If your handheld's controller setting is in Nintendo layout (A on the right),
the bottom button still counts as A here.

### `engine/EngineActivity.kt` (new)
Our engine screen. It **extends** `SDLActivity`, SDL's ready-made Activity, which creates
the drawing surface, loads the libraries, passes touch and controller input to C and calls
`main()` on a background thread. We override only:
- `getLibraries()` → `["SDL2", "boomhello"]`. Order matters: SDL2 must load first because
  our library depends on it. The **last** name is the one whose `main()` gets called.
- `getArguments()` → the string array the launcher put in the Intent. This becomes `argv`.
- `onDestroy()` → `exitProcess(0)` when the screen is finishing. **Why:** C code keeps its
  global variables in memory for as long as the process lives. Doom engines are written
  assuming every run starts from zero, so reusing a process causes strange bugs on the
  second launch. Ending the process guarantees a fresh start. It only ends the `:engine`
  process, never the launcher.
- `companion object { fun intent(...) }` → one place that knows how to build the Intent,
  so callers can't misspell the extra's key.

### `MainActivity.kt` and `ui/GameListScreen.kt` (changed)
- `GameListScreen` got an `onLaunch: (Game) -> Unit` parameter. Pressing A on an
  **Included** game calls it; Import-to-unlock games still just show their message.
  **Why a parameter and not `startActivity` inside the screen?** The screen only reports
  what the player picked; the Activity decides what that means. That keeps the screen
  previewable (the `@Preview` passes nothing) and lets milestone 3 change "launch" without
  touching the UI.
- `MainActivity.launchNativeTest()` builds the argument list
  (`-game freedoom1 -startcolour 0`) and starts `EngineActivity`. Freedoom 1 starts orange
  and Freedoom 2 starts blue, so you can see the arguments arrived in C.

### `AndroidManifest.xml` (changed)
- New `<activity android:name=".engine.EngineActivity">` with:
  - `android:process=":engine"`: a separate process (the leading `:` means "private to this
    app"). If C code crashes, which it will at some point while we port engines, only that
    process dies and the launcher survives.
  - `exported="false"`: other apps can't start it.
  - `screenOrientation="sensorLandscape"`: landscape either way up.
  - `preferMinimalPostProcessing="true"`: asks a TV or external display for its low-lag game mode.
  - the same `configChanges` idea as milestone 1, so plugging in a controller doesn't restart it.
- `uses-feature glEsVersion 0x00020000`: SDL draws with OpenGL ES 2.0.
- `uses-permission VIBRATE`: SDL's controller rumble needs it (the engines will use it).

### `res/values/themes.xml` (changed)
`Theme.BoomDroid.Engine`: fullscreen and black, so there's no status bar or flash of the
launcher's colour behind the game.

### `app/build.gradle.kts` (changed)
- `ndkVersion = "27.3.13750724"`: pin the C compiler version so every machine builds the same `.so`.
- `ndk { abiFilters += "arm64-v8a" }`: build C code only for 64-bit ARM. All three of your
  handhelds use it, and so does the Android emulator on an Apple-silicon Mac. Each extra
  CPU type would double the native build time and add to the APK size.
- `externalNativeBuild { cmake { path = ...; version = "3.22.1" } }`: tells Gradle "there is
  C code; run CMake with this file". Gradle then copies the resulting `.so` files into the
  APK under `lib/arm64-v8a/`.
- `sourceSets { java.srcDir("../third_party/SDL/android-project/app/src/main/java") }`:
  SDL's Java half (`SDLActivity` and friends) lives in the submodule. This line compiles it
  into our app straight from there, instead of copying files that would go stale on upgrade.
- `versionName = "0.2.0-m2"`.

### `.github/workflows/build.yml` (changed)
- `submodules: recursive` on checkout, otherwise SDL's folder would be empty and CMake would fail.
- A step that installs exactly NDK 27.3.13750724 and CMake 3.22.1 with `sdkmanager`, so the
  build doesn't depend on what GitHub happened to preinstall.
- A separate "Validate Gradle wrapper jars" step with `allow-checksums`. It checks every `gradle-wrapper.jar`
  in the checkout against Gradle's list of official jars, so a tampered one can't sneak in.
  SDL's sample project ships a wrapper jar that isn't on the list. We never run it, so we
  allow exactly that one file by its SHA-256 fingerprint rather than switching the check off.

### `README.md` (changed)
Status table, the submodule clone instructions, and a note that SDL2 is zlib-licensed
(which is compatible with our GPLv3).

## Try it

**Get the code:** in your existing clone, `git pull` then `git submodule update --init`.
Android Studio may ask to install the NDK and CMake; say yes.

**Without building:** open the pull request's **Checks** → the "Build APK" run →
*Artifacts* → `boomdroid-debug-apk`, and sideload it like last time. The APK is bigger now
(it contains `libSDL2.so`).

**Done when**, on the Thor, Odin and Retroid Pocket Duo:
1. Highlight *Freedoom: Phase 1*, press A: the screen goes orange with a pulsing white square.
2. Press A: the colour changes (orange → blue → green → purple → yellow → red → orange).
3. Tapping the screen also changes the colour.
4. B returns to the game list, with no crash.
5. *Freedoom: Phase 2* opens on **blue** (that's the `-startcolour` argument working).
6. Open it and quit a few times in a row: it should start fresh each time.

**If it doesn't work**, the log tells you why. With USB debugging on, run
`adb logcat -s SDL SDL/APP AndroidRuntime` (or filter Logcat in Android Studio by `SDL`)
and look for the `BoomDroid native hello` lines and the argument list.

## Next: milestone 3
Replace `hello.c` with Chocolate Doom: add it (plus SDL_mixer and SDL_net) as submodules,
build it with CMake, bundle the Freedoom WADs, and pass `-iwad` instead of `-startcolour`.
Done when you can play E1M1 with the built-in controls.
