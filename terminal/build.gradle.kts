plugins {
    alias(libs.plugins.android.library)
}

// Vendored terminal emulator and view from termux/termux-app (GPL-3.0-only).
// See THIRD_PARTY.md in the repository root for provenance and the list of modifications.
android {
    namespace = "com.termux.view"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // Upstream code, kept as close to the original as possible so it stays diffable.
        checkOnly.clear()
        abortOnError = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    api(libs.androidx.annotation)

    testImplementation(libs.junit)
}
