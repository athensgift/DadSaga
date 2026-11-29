plugins {
    id("dadsaga.android-library")
    id("dadsaga.strings")
}

// Only resources, generated from the string catalogs (ADR-0085 §2): no code and no manifest of its own.
android {
    androidResources {
        enable = true
    }
}
