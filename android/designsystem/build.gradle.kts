plugins {
    id("dadsaga.android-library")
    id("dadsaga.design-tokens")
    id("dadsaga.compose")
}

dependencies {
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
}
