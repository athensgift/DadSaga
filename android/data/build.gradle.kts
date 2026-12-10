plugins {
    id("dadsaga.android-library")
    id("dadsaga.contract-replay")
    // The saga's database: Room 3 on the bundled SQLite, its schema exported into `schemas` (ADR-0088).
    id("dadsaga.room")
}

android {
    // The photo codec's instrumented tests run only by hand, on the emulator (ADR-0089 §6); `check` compiles them.
    defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    // The game content, read where the Swift core keeps it and never copied (ADR-0084 §3). Java resources, not
    // assets: the class loader reads them, so the loader needs no Context and its tests run on the JVM. Only the
    // content's JSON is packaged, whatever else that folder comes to hold.
    sourceSets.named("main") {
        resources.srcDir(rootProject.file("../Packages/DadSagaKit/Sources/Data/Resources"))
        resources.filter.include("*.json")
    }
    // The copy's fixture, also read on the emulator by the copy's instrumented tests (ADR-0090 §9).
    sourceSets.named("androidTest") {
        resources.srcDir("src/test/resources")
    }
}

dependencies {
    implementation(project(":application"))
    implementation(project(":domain"))
    implementation(libs.kotlinx.serialization.json)
    // The store's lock and its dispatcher (ADR-0088 §4).
    implementation(libs.kotlinx.coroutines.core)
    // The preferences (ADR-0089 §7).
    implementation(libs.datastore.preferences.core)
    // The Application doubles, for the replays that run the use cases (ADR-0087 §6).
    testImplementation(testFixtures(project(":application")))
    // The contract's harness (ADR-0093 §6).
    testImplementation(project(":contractreplay"))
    // The film's clips, for the timing golden's fades (ADR-0118 §4).
    testImplementation(project(":filmkit"))
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
