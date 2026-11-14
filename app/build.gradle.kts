// Build file for the launcher app module.
import java.net.URI
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application)  // "this module produces an installable APK"
    alias(libs.plugins.kotlin.android)       // compile Kotlin for Android
    alias(libs.plugins.kotlin.compose)       // the Compose compiler, which turns @Composable functions into UI code
    alias(libs.plugins.ksp)                  // runs Room's code generator at build time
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

// "preBuild" runs before every build, so the assets are in place before Android packs them.
tasks.named("preBuild") { dependsOn(prepareFreedoom) }

android {
    namespace = "io.github.itsretropup.boomdroid"  // package used for the generated R class
    compileSdk = 35                                // Android API we compile against (Android 15)

    // The NDK is the toolkit that compiles C/C++ for Android. Pinning the version means
    // your computer and GitHub's build machines produce the same .so files.
    ndkVersion = "27.3.13750724"

    defaultConfig {
        applicationId = "io.github.itsretropup.boomdroid" // unique ID of the installed app
        minSdk = 26        // Android 8.0: older than any AYN or Retroid handheld, so all of them are covered
        targetSdk = 35     // we have tested against Android 15 behaviour
        versionCode = 7    // whole number Android uses to tell which build is newer
        versionName = "0.8.5-raze"  // human-readable version shown to players

        ndk {
            // Which CPU types to build C code for. The AYN Thor, AYN Odin and Retroid Pocket Duo
            // are all 64-bit ARM, and so is the emulator on Apple-silicon Macs. Building only
            // this one keeps builds fast and the APK small. (Add "x86_64" for an Intel PC emulator.)
            abiFilters += "arm64-v8a"
        }
    }

    // Every APK must be signed, and Android only lets you install an update over an app
    // signed with the SAME key. Normally each computer (and each GitHub build machine) makes
    // its own random debug key, so a GitHub APK can't install over a local one or even over
    // the previous GitHub APK. Sharing one debug key in the repo fixes that.
    // This key is for debug builds only. Releases will use a private key kept out of git.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")  // app/debug.keystore
            storePassword = "android"           // Android's standard, public debug passwords
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            // Shrinking is off for now; we turn it on (with rules for the engines) before a public release.
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true  // enable Jetpack Compose for this module
    }

    // Tells Gradle to run CMake to build our C code, and where its recipe is.
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"  // the CMake that ships in the Android SDK
        }
    }

    packaging {
        jniLibs {
            // All three modules build libSDL2.so from the same SDL source with the same
            // settings (the uzdoom and raze engines link against it). Keep one copy.
            pickFirsts += "**/libSDL2.so"
        }
    }

    sourceSets {
        getByName("main") {
            // SDL's Java half (SDLActivity and friends) lives inside the SDL submodule.
            // Adding its folder here compiles it into our app without copying any files.
            java.srcDir("../third_party/SDL/android-project/app/src/main/java")
            // The Freedoom files downloaded by the task below become APK assets
            // (files packed inside the APK that the app can read at run time).
            assets.srcDir(freedoomAssetsDir)
        }
    }
}

// Room writes a JSON description of the database tables here for each version
// (app/schemas/.../2.json). ProfileSchemaTest reads it to check our hand-written migration.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

kotlin {
    compilerOptions {
        // Kotlin must produce the same bytecode level as the Java settings above.
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":uzdoom"))                // the UZDoom engine and its data files
    implementation(project(":raze"))                  // the Raze engine (Build games) and its data files
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)   // run slow work (copying WADs) off the UI thread
    implementation(libs.androidx.activity.compose)    // lets an Activity show Compose UI (setContent)

    // The BOM sets versions, so the Compose libraries below don't need their own.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)   // ready-made Material buttons, cards, colours
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling) // @Preview support in Android Studio, debug builds only
    implementation(libs.androidx.lifecycle.runtime.ktx) // lifecycleScope, for the import coroutine

    // Room, the game library database. "ksp" means: run this at BUILD time. Room's compiler
    // reads our @Entity/@Dao/@Database classes and writes the SQL code behind them for us.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)            // suspend functions and Flow support
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)                    // app/src/test: tests that run on the build machine
    // Android has a JSON reader (org.json) built in, but in tests on a PC it's only an empty
    // stand-in. This adds the real one, for SteamGridDbTest.
    testImplementation(libs.org.json)
}
