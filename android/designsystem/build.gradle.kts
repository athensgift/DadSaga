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
}
