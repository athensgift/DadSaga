plugins {
    id("dadsaga.android-library")
}

android {
    // The writer's instrumented tests run only by hand, on the emulator and a phone (ADR-0118 §6); `check` compiles
    // them.
    defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    // The read-back writes the longest film `contract/rules/saga-film-timing.json` times.
    sourceSets.named("androidTest") { assets.srcDir(rootProject.file("../contract/rules")) }
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
