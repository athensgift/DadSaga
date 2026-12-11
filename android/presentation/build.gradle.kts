plugins {
    id("dadsaga.android-library")
    id("dadsaga.compose")
    id("dadsaga.contract-replay")
}

android {
    // The root's instrumented tests run only by hand, on the emulator (ADR-0096 §10); `check` compiles them.
    defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
}

dependencies {
    implementation(project(":application"))
    implementation(project(":domain"))
    implementation(project(":designsystem"))
    implementation(project(":localization"))
    implementation(project(":heroart"))
    implementation(project(":filmkit"))
    implementation(libs.compose.foundation)
    // BackHandler (ADR-0096 §5).
    implementation(libs.androidx.activity.compose)
    // The root's view model, collected with the lifecycle (ADR-0096 §3).
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.core)
    // The Application doubles (ADR-0087 §6).
    testImplementation(testFixtures(project(":application")))
    testImplementation(libs.kotlinx.coroutines.test)
    // The film camera's golden, replayed on the JVM (ADR-0122 §2).
    testImplementation(project(":contractreplay"))
    // The test manifest's activity is in this library's own test APK, as `:designsystem`'s (ADR-0092 §6).
    // The film measured with the platform's face detector, in the test's own package (ADR-0122 §8).
    androidTestImplementation(project(":data"))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
