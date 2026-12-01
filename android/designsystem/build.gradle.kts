plugins {
    id("dadsaga.android-library")
    id("dadsaga.design-tokens")
    id("dadsaga.compose")
}

// The theme's API returns Compose's and Material's types, so its users get them through this module.
dependencies {
    api(libs.compose.ui)
    api(libs.compose.material3)
    implementation(libs.compose.foundation)
    // The components' instrumented tests, run by hand on the emulator (ADR-0092 §6). The test manifest's activity is in
    // this library's own test APK, which instruments itself, so no build of the app carries it.
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
