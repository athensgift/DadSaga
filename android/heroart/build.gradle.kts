plugins {
    id("dadsaga.android-library")
    id("dadsaga.compose")
    id("dadsaga.contract-replay")
}

android {
    // The renderer's instrumented tests run only by hand, on the emulator (ADR-0093 §7); `check` compiles them.
    defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
}

dependencies {
    implementation(project(":designsystem"))
    implementation(libs.compose.foundation)
    // The hero art's goldens, replayed on the JVM (ADR-0093 §6).
    testImplementation(project(":contractreplay"))
    // The test manifest's activity is in this library's own test APK, as `:designsystem`'s (ADR-0092 §6).
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
