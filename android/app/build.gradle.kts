plugins {
    id("dadsaga.android-application")
    id("dadsaga.compose")
}

android {
    defaultConfig {
        // Permanent once published (ADR-0084 §2).
        applicationId = "app.dadsaga"
        // The shared major.minor with Android's own patch; both change on a release branch only (ADR-0083 §2, §3).
        versionName = "0.1.0"
        versionCode = 1
    }
    // The hero art's reference set, read in place by the debug build's showcase (ADR-0094 §5); the release has none.
    sourceSets.getByName("debug").assets.srcDir(rootDir.resolve("../contract/hero-art/reference"))
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":application"))
    implementation(project(":data"))
    implementation(project(":designsystem"))
    implementation(project(":localization"))
    implementation(project(":heroart"))
    implementation(project(":filmkit"))
    implementation(project(":presentation"))
    implementation(project(":widget"))

    // The debug build's showcase (ADR-0092 §7); the release build never has it.
    debugImplementation(libs.androidx.activity.compose)
    debugImplementation(libs.compose.foundation)
    debugImplementation(libs.compose.material3)
}
