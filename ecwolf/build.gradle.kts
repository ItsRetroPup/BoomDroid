// Build file for the ECWolf module: the ECWolf engine as libecwolf.so, plus its data file.
//
// ECWolf plays the Wolfenstein 3D engine games: Wolfenstein 3D, Spear of Destiny (and its two
// mission packs) and Super 3D Noah's Ark. It's a much smaller engine than UZDoom or Raze, but it
// follows the same pattern: its CMake build must be the *top* of its own CMake project, so it
// gets its own Gradle module (each Gradle module runs one native build).
//
// ECWolf never contains any game data: players copy their own game folders into iwads/.
plugins {
    alias(libs.plugins.android.library)
}

val ecwolfDir = rootProject.layout.projectDirectory.dir("third_party/ECWolf").asFile
val cppDir = layout.projectDirectory.dir("src/main/cpp").asFile
// Where host-build.cmake puts the build-machine tool (zipdir) and ecwolf.pk3.
val hostDir = layout.buildDirectory.dir("ecwolf-host").get().asFile
// What ends up in the APK's assets/ecwolf/ folder.
val assetsDir = layout.buildDirectory.dir("generated/ecwolf-assets").get().asFile
// Same CMake as the uzdoom and raze modules.
val cmakeVersion = "3.31.6"

android {
    namespace = "io.github.itsretropup.boomdroid.ecwolf"
    compileSdk = 35
    ndkVersion = "27.3.13750724"   // same NDK as the other modules

    defaultConfig {
        minSdk = 29
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild {
            cmake {
                arguments += listOf(
                    // Run our boomdroid.cmake right after ECWolf's project() line.
                    "-DCMAKE_PROJECT_ECWolf_INCLUDE=${File(cppDir, "boomdroid.cmake").absolutePath}",
                    "-DBOOMDROID_HOST_DIR=${hostDir.absolutePath}",
                    "-DANDROID_STL=c++_static",   // C++ standard library built into libecwolf.so
                )
                // Build only the game (ECWolf calls its target "engine"). ecwolf.pk3 is made by
                // buildEcwolfHost instead.
                targets += "engine"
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

    // Point CMake straight at ECWolf's own top-level CMakeLists.txt.
    externalNativeBuild {
        cmake {
            path = File(ecwolfDir, "CMakeLists.txt")
            version = cmakeVersion
        }
    }

    sourceSets {
        getByName("main") {
            assets.srcDir(assetsDir)
        }
    }
}

// Builds ECWolf's build-machine tool (zipdir) and packs ecwolf.pk3 (see src/main/cpp/host-build.cmake).
val buildEcwolfHost by tasks.registering(Exec::class) {
    description = "Builds ECWolf's zipdir tool and its ecwolf.pk3 resource file."
    val sdkCmake = android.sdkDirectory.resolve("cmake/$cmakeVersion/bin")
    val cmake = sdkCmake.resolve("cmake").takeIf { it.exists() }?.absolutePath ?: "cmake"
    val ninja = sdkCmake.resolve("ninja").takeIf { it.exists() }?.absolutePath ?: ""
    inputs.dir(File(ecwolfDir, "wadsrc"))
    inputs.file(File(cppDir, "host-build.cmake"))
    outputs.dir(hostDir)
    commandLine(
        cmake,
        "-DECWOLF_DIR=${ecwolfDir.absolutePath}",
        "-DHOST_DIR=${hostDir.absolutePath}",
        "-DNINJA=$ninja",
        "-P", File(cppDir, "host-build.cmake").absolutePath,
    )
}

// Copies what ECWolf reads at run time into assets/ecwolf/: just ecwolf.pk3 (its menus, fonts,
// and the definitions of every enemy and item). Its music synth (an AdLib emulator) is code.
val prepareEcwolfAssets by tasks.registering(Sync::class) {
    dependsOn(buildEcwolfHost)
    from(hostDir) {
        include("ecwolf.pk3")
        into("ecwolf")
    }
    into(assetsDir)
}

tasks.named("preBuild") { dependsOn(prepareEcwolfAssets) }
// The native build needs the host tool first.
tasks.configureEach {
    if (name.startsWith("configureCMake") || name.startsWith("buildCMake")) dependsOn(buildEcwolfHost)
}
