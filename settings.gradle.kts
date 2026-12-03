// settings.gradle.kts: the first file Gradle reads.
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

// ":app" is the launcher. The engines (Chocolate Doom in milestone 2, UZDoom after it)
// will join as their own modules, because each has its own C/C++ build.
include(":app")
include(":uzdoom")   // the UZDoom engine: its own module because its C++ build is large and self-contained
include(":raze")      // the Raze engine (Build games: Duke Nukem 3D, Blood, Shadow Warrior...), same shape as :uzdoom
include(":ecwolf")    // the ECWolf engine (Wolfenstein 3D, Spear of Destiny, Noah's Ark), same shape again
include(":vkquake")   // the vkQuake engine (Quake and its mission packs), with our own CMake file
