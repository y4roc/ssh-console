plugins {
    alias(libs.plugins.kotlin.jvm)
}

// Deliberately a plain JVM module, not an Android library: the SSH engine touches no Android
// API, so its tests — including the one that talks to a real in-process SSH server — run as
// fast JVM unit tests instead of needing an emulator.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(projects.core.model)

    api(libs.sshj)
    // sshj pulls in an older bcutil; keeping the Bouncy Castle artifacts on one version
    // avoids duplicate classes at packaging time.
    implementation(libs.bouncycastle.prov)
    implementation(libs.bouncycastle.util)
    implementation(libs.eddsa)
    implementation(libs.slf4j.api)
    implementation(libs.javax.inject)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mina.sshd.core)
    testImplementation(libs.slf4j.nop)
}
