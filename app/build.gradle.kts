import java.util.Properties

// Build file for the launcher app module.

plugins {
    alias(libs.plugins.android.application)  // "this module produces an installable APK"
    alias(libs.plugins.kotlin.android)       // compile Kotlin for Android
    alias(libs.plugins.kotlin.compose)       // the Compose compiler, which turns @Composable functions into UI code
    alias(libs.plugins.kotlin.serialization) // writes the JSON code for classes marked @Serializable (profiles)
}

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
        versionCode = 155  // whole number Android uses to tell which build is newer (old app was < 100)
        versionName = "0.4.0"  // human-readable version shown to players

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
            // Same for SDL_mixer and SDL_net, which the app (for Chocolate Doom and Crispy Doom) and the ecwolf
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
    implementation(libs.kotlinx.coroutines.android)   // run slow work (scanning, copying files) off the UI thread
    implementation(libs.kotlinx.serialization.json)   // profiles.json: your profiles, saved in the BoomDroid folder

    // The BOM sets versions, so the Compose libraries below don't need their own.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)  // layouts, text, focus, clickable: our own look, no Material
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling) // @Preview support in Android Studio

    testImplementation(libs.junit)                    // app/src/test: tests that run on the computer
}
