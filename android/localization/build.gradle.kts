plugins {
    id("dadsaga.android-library")
    id("dadsaga.strings")
}

// The resources generated from the string catalogs (ADR-0085 §2), the typed `Strings` over them and `LocalizedText`
// (ADR-0096 §2); no manifest of its own.
android {
    androidResources {
        enable = true
    }
}

dependencies {
    implementation(project(":domain"))
}
