import java.util.Properties

// Build file for the launcher app module.
import java.net.URI
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application)  // "this module produces an installable APK"
    alias(libs.plugins.kotlin.android)       // compile Kotlin for Android
    alias(libs.plugins.kotlin.compose)       // the Compose compiler, which turns @Composable functions into UI code
    alias(libs.plugins.kotlin.serialization) // writes the JSON code for classes marked @Serializable (profiles)
}

// --- Freedoom -------------------------------------------------------------------------
// Freedoom's two game files are ~28 MB each. Rather than store 57 MB of binaries in git,
// the build downloads the official release once, checks it is exactly the file we expect
// (its SHA-256 fingerprint), and unpacks the WADs and licence into the APK's assets.
val freedoomVersion = "0.13.0"
val freedoomUrl =
    "https://github.com/freedoom/freedoom/releases/download/v$freedoomVersion/freedoom-$freedoomVersion.zip"
val freedoomSha256 = "3f9b264f3e3ce503b4fb7f6bdcb1f419d93c7b546f4df3e874dd878db9688f59"
// The zip is kept in <repo>/.downloads (git-ignored) so a "clean" build doesn't download it again.
val freedoomZip = rootProject.layout.projectDirectory.file(".downloads/freedoom-$freedoomVersion.zip").asFile
val freedoomAssetsDir = layout.buildDirectory.dir("generated/freedoom-assets").get().asFile

val prepareFreedoom by tasks.registering {
    description = "Downloads Freedoom $freedoomVersion and unpacks it into the APK assets."
    // Declaring inputs and outputs lets Gradle skip this task when nothing changed.
    inputs.property("sha256", freedoomSha256)
    outputs.dir(freedoomAssetsDir)
    doLast {
        fun sha256(file: File): String = MessageDigest.getInstance("SHA-256")
            .digest(file.readBytes()).joinToString("") { "%02x".format(it) }

        if (!freedoomZip.exists() || sha256(freedoomZip) != freedoomSha256) {
            logger.lifecycle("Downloading $freedoomUrl")
            freedoomZip.parentFile.mkdirs()
            URI(freedoomUrl).toURL().openStream().use { input ->
                freedoomZip.outputStream().use { output -> input.copyTo(output) }
            }
            val actual = sha256(freedoomZip)
            if (actual != freedoomSha256) {
                freedoomZip.delete()
                throw GradleException("Freedoom download is corrupt or changed (SHA-256 $actual)")
            }
        }
        // Copy just the files we need into assets/freedoom/, dropping the zip's top folder.
        delete(freedoomAssetsDir)
        copy {
            from(zipTree(freedoomZip)) {
                include("*/freedoom1.wad", "*/freedoom2.wad", "*/COPYING.txt", "*/CREDITS.txt")
                eachFile { path = "freedoom/$name" }
                includeEmptyDirs = false
            }
            into(freedoomAssetsDir)
        }
    }
}

// --- LibreQuake -----------------------------------------------------------------------
// A free Quake made from scratch (art and sounds BSD-3, game code GPL-2). Alex chose to bundle
// the "lite" release (2026-12-05). Same idea as Freedoom: download once, check the fingerprint,
// unpack only what the game needs (the two PAKs, the music) plus the licence files.
val libreQuakeVersion = "0.09-beta"
val libreQuakeUrl =
    "https://github.com/lavenderdotpet/LibreQuake/releases/download/v$libreQuakeVersion/lite.zip"
val libreQuakeSha256 = "428e736b2f01d953e09a08c60bee975bdc4a0ac2219e97fa095c8af41754da83"
val libreQuakeZip = rootProject.layout.projectDirectory.file(".downloads/librequake-$libreQuakeVersion-lite.zip").asFile
val libreQuakeAssetsDir = layout.buildDirectory.dir("generated/librequake-assets").get().asFile

val prepareLibreQuake by tasks.registering {
    description = "Downloads LibreQuake $libreQuakeVersion (lite) and unpacks it into the APK assets."
    inputs.property("sha256", libreQuakeSha256)
    outputs.dir(libreQuakeAssetsDir)
    doLast {
        fun sha256(file: File): String = MessageDigest.getInstance("SHA-256")
            .digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        if (!libreQuakeZip.exists() || sha256(libreQuakeZip) != libreQuakeSha256) {
            logger.lifecycle("Downloading $libreQuakeUrl")
            libreQuakeZip.parentFile.mkdirs()
            URI(libreQuakeUrl).toURL().openStream().use { input ->
                libreQuakeZip.outputStream().use { output -> input.copyTo(output) }
            }
            val actual = sha256(libreQuakeZip)
            if (actual != libreQuakeSha256) {
                libreQuakeZip.delete()
                throw GradleException("LibreQuake download is corrupt or changed (SHA-256 $actual)")
            }
        }
        // assets/librequake/id1/... (the zip's top folder "lite/" dropped).
        delete(libreQuakeAssetsDir)
        copy {
            from(zipTree(libreQuakeZip)) {
                include(
                    "lite/id1/pak0.pak", "lite/id1/pak1.pak", "lite/id1/music/*.ogg",
                    "lite/id1/docs/COPYING", "lite/id1/docs/CREDITS", "lite/id1/docs/README-IMPORTANT-LICENCE-INFO",
                    "lite/id1/docs/misc-docs/COPYING", "lite/id1/docs/misc-docs/pop.lmp.md",
                )
                eachFile { path = "librequake/" + path.removePrefix("lite/") }
                includeEmptyDirs = false
            }
            into(libreQuakeAssetsDir)
        }
    }
}

// "preBuild" runs before every build, so the assets are in place before Android packs them.
tasks.named("preBuild") { dependsOn(prepareFreedoom, prepareLibreQuake) }

android {
    namespace = "io.github.itsretropup.boomdroid"  // package used for the generated R class
    compileSdk = 35                                // Android API we compile against (Android 15)

    // The NDK is the toolkit that compiles C for Android. Pinning its version means every
    // computer produces the same engine libraries (.so files).
    ndkVersion = "27.3.13750724"

    defaultConfig {
        applicationId = "io.github.itsretropup.boomdroid" // unique ID of the installed app
        minSdk = 29        // Android 10: the AYN Thor, Odin and Retroid Pocket Duo all run newer
        targetSdk = 35     // we test against Android 15 behaviour
        versionCode = 130  // whole number Android uses to tell which build is newer (old app was < 100)
        versionName = "0.13.0-beta.1"  // human-readable version shown to players

        ndk {
            // Which CPU types to build the C engines for. The AYN Thor, Odin and Retroid Pocket
            // Duo are all 64-bit ARM. Building only that one keeps builds fast and the APK small.
            abiFilters += "arm64-v8a"
        }
    }

    // Every APK must be signed, and Android only installs an update over an app signed with
    // the SAME key. Sharing one debug key in the repo means every debug build, from any
    // computer, installs over the last one. Releases will use a private key kept out of git.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")  // app/debug.keystore
            storePassword = "android"           // Android's standard, public debug passwords
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // The release key is private and never goes in git. Its details live in
        // keystore.properties at the project's top level (listed in .gitignore):
        //   storeFile=/path/to/boomdroid-release.jks
        //   storePassword=...
        //   keyAlias=boomdroid
        //   keyPassword=...
        // Without that file there is no "release" signing config, and assembleRelease makes an
        // unsigned APK instead of failing.
        val keystoreFile = rootProject.file("keystore.properties")
        if (keystoreFile.exists()) {
            val keys = Properties().apply { keystoreFile.inputStream().use { load(it) } }
            create("release") {
                storeFile = file(keys.getProperty("storeFile"))
                storePassword = keys.getProperty("storePassword")
                keyAlias = keys.getProperty("keyAlias")
                keyPassword = keys.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false  // shrinking comes later, with rules for the engines
            signingConfig = signingConfigs.findByName("release")  // null (unsigned) when there is no keystore.properties
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true  // enable Jetpack Compose for this module
    }

    // Tells Gradle to run CMake to build the C engines, and where the recipe is.
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"  // the CMake that ships in the Android SDK
        }
    }

    packaging {
        jniLibs {
            // The app and the uzdoom, raze and ecwolf modules all build libSDL2.so from the same SDL
            // source with the same settings (the engines link against it). Keep one copy.
            pickFirsts += "**/libSDL2.so"
            // Same for SDL_mixer and SDL_net, which the app (for Chocolate Doom) and the ecwolf
            // module both build, identically.
            pickFirsts += "**/libSDL2_mixer.so"
            pickFirsts += "**/libSDL2_net.so"
        }
    }

    sourceSets {
        getByName("main") {
            // SDL's Java half (SDLActivity and friends) lives inside the SDL submodule.
            // Adding its folder here compiles it into our app without copying any files.
            java.srcDir("../third_party/SDL/android-project/app/src/main/java")
            // The Freedoom files that prepareFreedoom unpacks become APK assets
            // (files packed inside the APK that the app can read at run time).
            assets.srcDir(freedoomAssetsDir)
            assets.srcDir(libreQuakeAssetsDir)
            // Five sounds missing from LibreQuake 0.09-beta (see src/main/librequake-fixes/README.md).
            assets.srcDir("src/main/librequake-fixes/assets")
        }
    }
}

kotlin {
    compilerOptions {
        // Kotlin must produce the same bytecode level as the Java settings above.
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":uzdoom"))                // the UZDoom engine (libuzdoom.so) and its data files
    implementation(project(":raze"))                  // the Raze engine (libraze.so) for the Build games, and its data files
    implementation(project(":ecwolf"))                // the ECWolf engine (libecwolf.so) for the Wolfenstein games, and ecwolf.pk3
    implementation(project(":vkquake"))               // the vkQuake engine (libvkquake.so) for Quake
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)    // lets an Activity show Compose UI (setContent)
    implementation(libs.kotlinx.coroutines.android)   // run slow work (copying Freedoom) off the UI thread
    implementation(libs.kotlinx.serialization.json)   // profiles.json: your profiles, saved in the BoomDroid folder

    // The BOM sets versions, so the Compose libraries below don't need their own.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)  // layouts, text, focus, clickable: our own look, no Material
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling) // @Preview support in Android Studio

    testImplementation(libs.junit)                    // app/src/test: tests that run on the computer
}
