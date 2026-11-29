plugins {
    id("dadsaga.android-application")
}

android {
    defaultConfig {
        // Permanent once published (ADR-0084 §2).
        applicationId = "app.dadsaga"
        // The shared major.minor with Android's own patch; both change on a release branch only (ADR-0083 §2, §3).
        versionName = "0.1.0"
        versionCode = 1
    }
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
}
