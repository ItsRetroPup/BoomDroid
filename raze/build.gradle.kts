// Build file for the Raze module: the Raze engine as libraze.so, plus its data files.
//
// Raze plays the "Build engine" games of the 1990s: Duke Nukem 3D, Blood, Shadow Warrior,
// Redneck Rampage, PowerSlave/Exhumed, NAM and WWII GI. It's made by the same people as
// GZDoom and shares most of its code, so this module is a near copy of the uzdoom module.
// Like UZDoom, Raze's build must be the *top* of its CMake project, so it gets its own module
// (each Gradle module runs one native build).
//
// Raze never contains any game data: players copy their own game folders into iwads/.
plugins {
    alias(libs.plugins.android.library)
}

val razeDir = rootProject.layout.projectDirectory.dir("third_party/Raze").asFile
val sdlInclude = rootProject.layout.projectDirectory.dir("third_party/SDL/include").asFile
val cppDir = layout.projectDirectory.dir("src/main/cpp").asFile
// The stand-ins (glib-stub, vpx-stub) and the sound file readers are shared with UZDoom and
// live in the uzdoom module's cpp folder, so there's one copy of each.
val sharedCppDir = rootProject.layout.projectDirectory.dir("uzdoom/src/main/cpp").asFile
// Where host-build.cmake puts the build-machine tools and raze.pk3.
val hostDir = layout.buildDirectory.dir("raze-host").get().asFile
// What ends up in the APK's assets/raze/ folder.
val assetsDir = layout.buildDirectory.dir("generated/raze-assets").get().asFile
// Same CMake as the uzdoom module (OpenAL Soft needs 3.26 or newer).
val cmakeVersion = "3.31.6"

android {
    namespace = "io.github.itsretropup.boomdroid.raze"
    compileSdk = 35
    ndkVersion = "27.3.13750724"   // same NDK as the other modules

    defaultConfig {
        minSdk = 29
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild {
            cmake {
                arguments += listOf(
                    // Run our boomdroid.cmake right after Raze's project() line.
                    "-DCMAKE_PROJECT_Raze_INCLUDE=${File(cppDir, "boomdroid.cmake").absolutePath}",
                    "-DBOOMDROID_HOST_DIR=${hostDir.absolutePath}",
                    "-DANDROID_STL=c++_static",   // C++ standard library built into libraze.so
                )
                // Build only the game (and what it needs). raze.pk3 is made by buildRazeHost.
                targets += "raze"
            }
        }
    }

    buildTypes {
        debug {
            externalNativeBuild {
                cmake {
                    // Optimised, with debug information for crash reports (see the uzdoom module).
                    arguments += listOf("-DCMAKE_BUILD_TYPE=RelWithDebInfo", "-DFORCE_NO_LTO=ON")
                }
            }
        }
    }

    // Point CMake straight at Raze's own top-level CMakeLists.txt.
    externalNativeBuild {
        cmake {
            path = File(razeDir, "CMakeLists.txt")
            version = cmakeVersion
        }
    }

    sourceSets {
        getByName("main") {
            assets.srcDir(assetsDir)
        }
    }
}

// Builds Raze's build-machine tools and raze.pk3 (see src/main/cpp/host-build.cmake).
val buildRazeHost by tasks.registering(Exec::class) {
    description = "Builds Raze's host tools and its raze.pk3 resource file."
    val sdkCmake = android.sdkDirectory.resolve("cmake/$cmakeVersion/bin")
    val cmake = sdkCmake.resolve("cmake").takeIf { it.exists() }?.absolutePath ?: "cmake"
    val ninja = sdkCmake.resolve("ninja").takeIf { it.exists() }?.absolutePath ?: ""
    inputs.dir(File(razeDir, "wadsrc"))
    inputs.file(File(cppDir, "host-build.cmake"))
    outputs.dir(hostDir)
    commandLine(
        cmake,
        "-DRAZE_DIR=${razeDir.absolutePath}",
        "-DHOST_DIR=${hostDir.absolutePath}",
        "-DNINJA=$ninja",
        "-DSDL_INCLUDE_DIR=${sdlInclude.absolutePath}",
        "-DSHARED_CPP=${sharedCppDir.absolutePath}",
        "-P", File(cppDir, "host-build.cmake").absolutePath,
    )
}

// Copies what Raze reads at run time into assets/raze/: raze.pk3 and its General MIDI
// soundfont (for music). Raze's FM synth banks are built into its code, so there are none to copy.
val prepareRazeAssets by tasks.registering(Sync::class) {
    dependsOn(buildRazeHost)
    from(hostDir) {
        include("raze.pk3")
        into("raze")
    }
    from(File(razeDir, "soundfont")) {
        include("raze.sf2")
        into("raze/soundfonts")
    }
    into(assetsDir)
}

tasks.named("preBuild") { dependsOn(prepareRazeAssets) }
// The native build needs the host tools first.
tasks.configureEach {
    if (name.startsWith("configureCMake") || name.startsWith("buildCMake")) dependsOn(buildRazeHost)
}
