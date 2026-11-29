plugins {
    id("dadsaga.android-library")
}

dependencies {
    implementation(project(":application"))
    implementation(project(":domain"))
    implementation(project(":designsystem"))
    implementation(project(":localization"))
    implementation(project(":heroart"))
    implementation(project(":filmkit"))
}
