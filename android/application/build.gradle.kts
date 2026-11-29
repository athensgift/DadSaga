plugins {
    id("dadsaga.kotlin-jvm")
    // The test doubles, shared with :data's contract replays (ADR-0087 §6).
    `java-test-fixtures`
}

dependencies {
    api(project(":domain"))
    implementation(libs.kotlinx.coroutines.core)
    // `CommitsThenWaits` holds a `CompletableDeferred`.
    testFixturesImplementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
