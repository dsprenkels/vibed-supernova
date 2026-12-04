pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    // Versions live here (not in the root build file) so building only :core
    // doesn't need to download the Android plugin.
    plugins {
        id("com.android.application") version "8.7.3"
        id("org.jetbrains.kotlin.android") version "2.0.21"
        id("org.jetbrains.kotlin.jvm") version "2.0.21"
        id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
        id("io.github.takahirom.roborazzi") version "1.43.0"
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google's mirror of Maven Central first: Maven Central itself often answers
        // GitHub's build machines with "429 Too Many Requests".
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}
rootProject.name = "VibedSupernova"

// The learning engine (notes, spaced repetition, XP, streaks, reminders) is plain Kotlin
// and builds anywhere. The Android app needs an Android SDK: GitHub's runners and
// Android Studio have one (ANDROID_HOME or local.properties).
include(":core")
if (System.getenv("ANDROID_HOME") != null || System.getenv("ANDROID_SDK_ROOT") != null ||
    file("local.properties").exists()
) {
    include(":app")
}
