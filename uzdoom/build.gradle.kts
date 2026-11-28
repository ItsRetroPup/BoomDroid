// Build file for the UZDoom module: the UZDoom engine as libuzdoom.so, plus its data files.
//
// Why a separate module? Each Gradle module can run ONE native (CMake) build. The app
// module's builds SDL and Chocolate Doom with our own CMakeLists.txt. UZDoom has a large
// build of its own that must be the *top* of its CMake project, so it gets its own module.
// This is an Android *library* module: the app depends on it, and its .so files and assets
// are merged into the app's APK.
plugins {
    alias(libs.plugins.android.library)
}

val uzdoomDir = rootProject.layout.projectDirectory.dir("third_party/UZDoom").asFile
val sdlInclude = rootProject.layout.projectDirectory.dir("third_party/SDL/include").asFile
val cppDir = layout.projectDirectory.dir("src/main/cpp").asFile
// Where host-build.cmake puts the build-machine tools and the .pk3 files.
val hostDir = layout.buildDirectory.dir("uzdoom-host").get().asFile
// What ends up in the APK's assets/uzdoom/ folder.
val assetsDir = layout.buildDirectory.dir("generated/uzdoom-assets").get().asFile
// A newer CMake than the app module's 3.22.1: OpenAL Soft's build uses features from CMake 3.26
// ($<BUILD_LOCAL_INTERFACE:...>). The Android SDK Manager installs it like any other version.
// Also update the "Install NDK and CMake" step in .github/workflows/build.yml if this changes.
val cmakeVersion = "3.31.6"

android {
    namespace = "io.github.itsretropup.boomdroid.uzdoom"
    compileSdk = 35
    ndkVersion = "27.3.13750724"   // same NDK as the app module

    defaultConfig {
        minSdk = 29   // same as the app
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild {
            cmake {
                arguments += listOf(
                    // Run our boomdroid.cmake right after UZDoom's project() line.
                    "-DCMAKE_PROJECT_UZDoom_INCLUDE=${File(cppDir, "boomdroid.cmake").absolutePath}",
                    "-DBOOMDROID_HOST_DIR=${hostDir.absolutePath}",
                    "-DANDROID_STL=c++_static",   // C++ standard library built into libuzdoom.so
                )
                // Build only the game (and what it needs), not UZDoom's .pk3 files: those are
                // made once by buildUzdoomHost, below.
                targets += "zdoom"
            }
        }
    }

    buildTypes {
        debug {
            externalNativeBuild {
                cmake {
                    // UZDoom is a big C++ program: unoptimised (Debug) it runs far too slowly
                    // to play, even for testing. RelWithDebInfo is optimised but keeps debug
                    // information for crash reports. Link-time optimisation is off because it
                    // makes every build several minutes slower.
                    arguments += listOf("-DCMAKE_BUILD_TYPE=RelWithDebInfo", "-DFORCE_NO_LTO=ON")
                }
            }
        }
    }

    // Point CMake straight at UZDoom's own top-level CMakeLists.txt.
    externalNativeBuild {
        cmake {
            path = File(uzdoomDir, "CMakeLists.txt")
            version = cmakeVersion
        }
    }

    sourceSets {
        getByName("main") {
            assets.srcDir(assetsDir)
        }
    }
}

// Builds UZDoom's build-machine tools and .pk3 files (see src/main/cpp/host-build.cmake).
val buildUzdoomHost by tasks.registering(Exec::class) {
    description = "Builds UZDoom's host tools and its .pk3 resource files."
    // Use the CMake and Ninja that come with the Android SDK, so nothing extra is needed.
    val sdkCmake = android.sdkDirectory.resolve("cmake/$cmakeVersion/bin")
    val cmake = sdkCmake.resolve("cmake").takeIf { it.exists() }?.absolutePath ?: "cmake"
    val ninja = sdkCmake.resolve("ninja").takeIf { it.exists() }?.absolutePath ?: ""
    inputs.dir(File(uzdoomDir, "wadsrc"))
    inputs.file(File(cppDir, "host-build.cmake"))
    outputs.dir(hostDir)
    commandLine(
        cmake,
        "-DUZDOOM_DIR=${uzdoomDir.absolutePath}",
        "-DHOST_DIR=${hostDir.absolutePath}",
        "-DNINJA=$ninja",
        "-DSDL_INCLUDE_DIR=${sdlInclude.absolutePath}",
        "-DVPX_INCLUDE_DIR=${File(cppDir, "vpx-stub/include").absolutePath}",
        "-P", File(cppDir, "host-build.cmake").absolutePath,
    )
}

// Copies what UZDoom reads at run time into assets/uzdoom/: its .pk3 files, the General MIDI
// soundfont (for music) and the FM synth instrument banks.
val prepareUzdoomAssets by tasks.registering(Sync::class) {
    dependsOn(buildUzdoomHost)
    from(hostDir) {
        include("*.pk3")
        into("uzdoom")
    }
    from(File(uzdoomDir, "soundfont")) {
        include("uzdoom.sf2")
        into("uzdoom/soundfonts")
    }
    from(File(uzdoomDir, "fm_banks")) {
        include("GENMIDI.GS.wopl", "gs-by-papiezak-and-sneakernets.wopn")
        into("uzdoom/fm_banks")
    }
    into(assetsDir)
}

tasks.named("preBuild") { dependsOn(prepareUzdoomAssets) }
// The native build needs the host tools first.
tasks.configureEach {
    if (name.startsWith("configureCMake") || name.startsWith("buildCMake")) dependsOn(buildUzdoomHost)
}
