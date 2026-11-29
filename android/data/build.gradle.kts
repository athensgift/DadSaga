plugins {
    id("dadsaga.android-library")
    id("dadsaga.contract-replay")
}

dependencies {
    implementation(project(":application"))
    implementation(project(":domain"))
    implementation(libs.kotlinx.serialization.json)
}
