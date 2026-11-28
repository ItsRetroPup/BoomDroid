// Build file for the launcher app module.

plugins {
    alias(libs.plugins.android.application)  // "this module produces an installable APK"
    alias(libs.plugins.kotlin.android)       // compile Kotlin for Android
    alias(libs.plugins.kotlin.compose)       // the Compose compiler, which turns @Composable functions into UI code
}

android {
    namespace = "io.github.itsretropup.boomdroid"  // package used for the generated R class
    compileSdk = 35                                // Android API we compile against (Android 15)

    defaultConfig {
        applicationId = "io.github.itsretropup.boomdroid" // unique ID of the installed app
        minSdk = 29        // Android 10: the AYN Thor, Odin and Retroid Pocket Duo all run newer
        targetSdk = 35     // we test against Android 15 behaviour
        versionCode = 100  // whole number Android uses to tell which build is newer (old app was < 100)
        versionName = "0.1.0-skeleton"  // human-readable version shown to players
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
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false  // shrinking comes later, with rules for the engines
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true  // enable Jetpack Compose for this module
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
    implementation(libs.androidx.compose.foundation)  // layouts, text, focus, clickable: our own look, no Material
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling) // @Preview support in Android Studio

    testImplementation(libs.junit)                    // app/src/test: tests that run on the computer
}
