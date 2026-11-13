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
        minSdk = 26        // Android 8.0: older than any AYN or Retroid handheld, so all of them are covered
        targetSdk = 35     // we have tested against Android 15 behaviour
        versionCode = 1    // whole number Android uses to tell which build is newer
        versionName = "0.1.0-m1"  // human-readable version shown to players
    }

    buildTypes {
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
