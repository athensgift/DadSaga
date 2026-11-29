plugins {
    id("dadsaga.android-library")
}

dependencies {
    implementation(project(":application"))
    implementation(project(":domain"))
    implementation(libs.kotlinx.serialization.json)
}
