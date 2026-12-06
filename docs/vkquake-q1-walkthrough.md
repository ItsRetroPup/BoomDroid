# Quake milestone Q1: vkQuake builds and boots

Goal: vkQuake 1.37.0 (QuakeSpasm's gameplay with a Vulkan renderer) compiles inside BoomDroid and
plays Quake on the Thor. Quake isn't in the app's screens yet: that's Q2 (game list, import,
profiles). Plan: https://claude.ai/artifact/1UbtuZgqvesM71Aw2z7M8H

## The big idea

vkQuake has no Android version and builds with Meson, which Android's Gradle can't run. But it's
plain C in one folder, so we write the build ourselves: one CMake file listing the same source
files vkQuake's `meson.build` lists for Linux. Like the other engines, nothing under
`third_party/vkQuake` is edited. The few things Android does differently are handled in small
files of our own in `vkquake/src/main/cpp/compat/`, swapped in at link time.

## What was added, and why

| Piece | What it is | Why it's needed |
|---|---|---|
| `third_party/vkQuake` | vkQuake's source, pinned to tag 1.37.0 (Oct 2026) | The engine we compile. |
| `third_party/Vulkan-Headers` | Khronos's Vulkan header files, pinned to v1.4.341 | vkQuake 1.37 asks for newer Vulkan definitions than the NDK has. Headers are only descriptions; the real Vulkan is the phone's own `libvulkan.so`. |
| `vkquake/build.gradle.kts` | The Gradle module | One module per native build, as for UZDoom, Raze and ECWolf. |
| `vkquake/src/main/cpp/CMakeLists.txt` | Our replacement for `meson.build` | Lists the source files, adds SDL2 (shared with the other engines), links Android's Vulkan, and sets four switches: WAV sound, no CPU pinning (Android lacks it), the system memory allocator, and `-userdir` support. |
| `vkquake/tools/generate-sources.sh` + `generated/` | Shaders and `vkquake.pak`, made ahead of time | Vulkan only runs shaders (programs for the graphics chip) already compiled to SPIR-V. Meson does that with build-machine tools; we do it once with this script and commit the result (80 shaders, 5.6 MB of C), so the Mac needs nothing extra. Re-run it when moving vkQuake to a newer version. |
| `compat/execinfo.h` | Empty `backtrace()` | vkQuake prints a crash trace with it, but Android only has it from Android 13. Android logs its own crash trace anyway. |
| `compat/boomdroid_mkdir.c` | `mkdir` that steps over hidden folders | Android hides `/storage/emulated` from apps, so making `-userdir` one level at a time failed there. |
| `compat/boomdroid_stdout.c` | vkQuake's console text into logcat (`adb logcat -s vkQuake`) | Without it, everything Quake prints vanished, which made the next problem impossible to see. |
| `compat/boomdroid_vulkan.c` | Screen rotation | The Thor's top screen is a portrait panel on its side. Android tells Vulkan the screen is turned 90 degrees, and vkQuake doesn't expect that: it made no swapchain (so it crashed), then rebuilt everything every frame because Android kept answering "suboptimal" (so it hung on the loading screen). Our wrapper of vkQuake's function lookup reports the screen the way the player holds it and treats "suboptimal" as fine while turned; Android's compositor rotates the pictures, as for most Android games. |
| `Engine.VKQUAKE`, `VkQuake.kt` | The launcher | Builds the command line: `-basedir` (the Quake folder), `-userdir` (the profile's own saves and settings folder), full screen at the real screen size. |
| `ButtonMap` | The approved Quake layout: RT fire, X jump, right stick click swims down, LT run, Y scores, LB/RB weapons | Saved now so the Buttons step works later; vkQuake receives it in Q4. Two new actions, Swim down and Show scores. |
| Debug door in `MainActivity` | `adb shell am start ... -a ...DEBUG_VKQUAKE --es folder <folder>` | Until Q2 there's no way to pick Quake in the app. Debug builds only, removed in Q2. |

## Try it

    adb shell am start -n io.github.itsretropup.boomdroid/.MainActivity \
      -a io.github.itsretropup.boomdroid.action.DEBUG_VKQUAKE \
      --es folder "/storage/emulated/0/BoomDroid/iwads/Quake shareware"

## Results on the Thor (3 Dec 2026)

- Builds on the MacBook; `libvkquake.so` is about 2.7 MB. APK about 123 MiB.
- Quake shareware (id's official 1.06 `pak0.pak`, md5 checked) plays the demo full screen, the
  right way up. New Game reaches the Introduction map. Sound works. Select opens BoomDroid's
  menu, and Quit game returns Home.
- Still to check by hand: the controller in game, and the frame rate.

## Checked by tests

`VkQuakeTest` (command line, finding a Quake folder) and `ButtonMapTest` (the Quake layout).
