plugins {
    id("dadsaga.android-library")
    id("dadsaga.contract-replay")
}

dependencies {
    implementation(project(":designsystem"))
    // The hero art's goldens, replayed on the JVM (ADR-0093 §6).
    testImplementation(project(":contractreplay"))
}
