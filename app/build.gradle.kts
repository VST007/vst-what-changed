plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// About when the next version is planned. Around that day the app says so once. Choose it again for every release.
val nextVersionPlanned = "2026-12-22"

android {
    namespace = "com.vst.whatchanged"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.vst.whatchanged"
        minSdk = 33
        targetSdk = 36
        // 1.2.3 -> 10203, so 1.0 is 10000 and its betas are 9901, 9902... Raise both every time.
        versionCode = 9905
        versionName = "1.0-beta3-test1"
        buildConfigField("String", "NEXT_VERSION", "\"$nextVersionPlanned\"")
    }

    // One fixed debug key in the repo, so a new APK installs over the old one and keeps its snapshot.
    // A debug key is not a secret: never use it for a release.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // The real key is never in the repo: release.yml passes it in from GitHub's secrets (see RELEASING.md).
        // Without it, the release build still compiles but stays unsigned.
        val releaseKey = System.getenv("RELEASE_KEYSTORE")
        if (!releaseKey.isNullOrEmpty()) create("release") {
            storeFile = file(releaseKey)
            storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
            keyAlias = "vst-what-changed"
            keyPassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug" // a separate app, so test and release versions install side by side
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    // Leaves out a block that only Google can read. F-Droid doesn't accept it.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // The same versions as VST Walls.
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

// Show why a test failed in the build log.
tasks.withType<Test>().configureEach {
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}
