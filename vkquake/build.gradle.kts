// Build file for the vkQuake module: the Quake engine as libvkquake.so.
//
// vkQuake is QuakeSpasm (the reference engine for Quake maps and mods) with a Vulkan renderer,
// the graphics system Android handhelds like the Thor run best. Same shape as the other engine
// modules: one Gradle module per native build. vkQuake has no Android build of its own, so
// src/main/cpp/CMakeLists.txt is ours.
//
// vkQuake never contains any game data: players copy their own Quake folder into iwads/.
plugins {
    alias(libs.plugins.android.library)
}

val cmakeVersion = "3.31.6"   // same CMake as the other modules

android {
    namespace = "io.github.itsretropup.boomdroid.vkquake"
    compileSdk = 35
    ndkVersion = "27.3.13750724"   // same NDK as the other modules

    defaultConfig {
        minSdk = 29
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild {
            cmake {
                // Build only the game (and the SDL2 it needs).
                targets += "vkquake"
            }
        }
    }

    buildTypes {
        debug {
            externalNativeBuild {
                cmake {
                    // Optimised, with debug information for crash reports (see the uzdoom module).
                    arguments += listOf("-DCMAKE_BUILD_TYPE=RelWithDebInfo")
                }
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = cmakeVersion
        }
    }
}
