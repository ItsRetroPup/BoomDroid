// Build file for the launcher app module.
plugins {
    alias(libs.plugins.android.application)  // "this module produces an installable APK"
    alias(libs.plugins.kotlin.android)       // compile Kotlin for Android
    alias(libs.plugins.kotlin.compose)       // the Compose compiler, which turns @Composable functions into UI code
}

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
        versionCode = 1    // whole number Android uses to tell which build is newer
        versionName = "0.2.0-m2"  // human-readable version shown to players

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

    sourceSets {
        getByName("main") {
            // SDL's Java half (SDLActivity and friends) lives inside the SDL submodule.
            // Adding its folder here compiles it into our app without copying any files.
            java.srcDir("../third_party/SDL/android-project/app/src/main/java")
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
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)    // lets an Activity show Compose UI (setContent)

    // The BOM sets versions, so the Compose libraries below don't need their own.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)   // ready-made Material buttons, cards, colours
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling) // @Preview support in Android Studio, debug builds only
}
