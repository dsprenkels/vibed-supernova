import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    // Screenshots of the screens, made on GitHub (./gradlew recordRoborazziDebug).
    id("io.github.takahirom.roborazzi")
}

// Signing: either a keystore.properties file next to this one (not committed),
// or environment variables (used by the GitHub build).
val signingProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(key: String, env: String): String? =
    signingProps.getProperty(key) ?: System.getenv(env)

android {
    namespace = "nl.as8.vibed.supernova"
    compileSdk = 35

    defaultConfig {
        applicationId = "nl.as8.vibed.supernova"
        minSdk = 29
        targetSdk = 35
        // On GitHub every build gets a higher number, so updates install over the old app.
        val build = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
        versionCode = build
        versionName = "0.1.$build"
    }

    signingConfigs {
        create("release") {
            val storePath = signingValue("storeFile", "SIGNING_STORE_FILE")
            if (storePath != null) {
                storeFile = rootProject.file(storePath)
                storePassword = signingValue("storePassword", "SIGNING_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "SIGNING_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 removes unused code and resources (much smaller APK), but keeps
            // class/method names and line numbers so stack traces stay readable.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val cfg = signingConfigs.getByName("release")
            if (cfg.storeFile != null) signingConfig = cfg
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    implementation(project(":core"))

    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    testImplementation(composeBom)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.43.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.43.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.work:work-testing:2.10.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Robolectric normally downloads the Android framework jar while the tests run, and that
// download can fail on CI. Let Gradle fetch it (cached like any dependency) and run offline.
// The "i7" suffix must match the Robolectric version above (see its DefaultSdkProvider).
// Robolectric needs SDK 34 (ScreenshotTest's @Config) and SDK 35 (targetSdk, to load the app).
// One configuration each: in a single one Gradle would keep only the newest version.
val robolectricSdk34: Configuration by configurations.creating { isTransitive = false }
val robolectricSdk35: Configuration by configurations.creating { isTransitive = false }
dependencies {
    robolectricSdk34("org.robolectric:android-all-instrumented:14-robolectric-10818077-i7")
    robolectricSdk35("org.robolectric:android-all-instrumented:15-robolectric-12650502-i7")
}
val robolectricJarDir = layout.buildDirectory.dir("robolectric-jars")
tasks.withType<Test>().configureEach {
    val jars: FileCollection = robolectricSdk34 + robolectricSdk35
    val dir = robolectricJarDir.get().asFile
    inputs.files(jars)
    doFirst {
        dir.mkdirs()
        jars.files.forEach { it.copyTo(File(dir, it.name), overwrite = true) }
        logger.lifecycle("Robolectric jars in $dir: ${dir.list()?.joinToString()}")
    }
    systemProperty("robolectric.offline", "true")
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    systemProperty("robolectric.dependency.dir", dir.absolutePath)
}
