plugins {
    id("dadsaga.android-library")
    id("dadsaga.compose")
}

android {
    // The widget's instrumented tests run only by hand, on the emulator (ADR-0114 §11); `check` compiles them.
    defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
}

dependencies {
    implementation(project(":application"))
    implementation(project(":domain"))
    implementation(project(":designsystem"))
    implementation(project(":localization"))
    // The widget (ADR-0114 §4): `api`, because :app's receiver extends its class.
    api(libs.androidx.glance.appwidget)
    implementation(libs.kotlinx.coroutines.core)
    // Each widget's choice, in Glance's own state.
    implementation(libs.datastore.preferences.core)

    // The Application doubles (ADR-0087 §6).
    testImplementation(testFixtures(project(":application")))
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
