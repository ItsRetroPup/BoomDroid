// settings.gradle.kts — the first file Gradle reads.
// It says WHERE to download plugins and libraries from, and WHICH modules make up the project.

pluginManagement {
    repositories {
        google()            // Android Gradle Plugin and AndroidX live here
        mavenCentral()      // Kotlin and most other open-source libraries live here
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // Only allow the repositories listed here, so a module can't quietly add its own.
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "BoomDroid"

// ":app" is the launcher. Later milestones add native engine modules next to it.
include(":app")
// UZDoom, the second engine (milestone 6): its own module because it has its own native build.
include(":uzdoom")
// Raze, the third engine: the Build engine games (Duke Nukem 3D, Blood, Shadow Warrior...).
// Its own module for the same reason as UZDoom's.
include(":raze")
