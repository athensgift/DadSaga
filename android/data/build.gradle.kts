plugins {
    id("dadsaga.android-library")
    id("dadsaga.contract-replay")
}

android {
    // The game content, read where the Swift core keeps it and never copied (ADR-0084 §3). Java resources, not
    // assets: the class loader reads them, so the loader needs no Context and its tests run on the JVM. Only the
    // content's JSON is packaged, whatever else that folder comes to hold.
    sourceSets.named("main") {
        resources.srcDir(rootProject.file("../Packages/DadSagaKit/Sources/Data/Resources"))
        resources.filter.include("*.json")
    }
}

dependencies {
    implementation(project(":application"))
    implementation(project(":domain"))
    implementation(libs.kotlinx.serialization.json)
    // The Application doubles, for the replays that run the use cases (ADR-0087 §6).
    testImplementation(testFixtures(project(":application")))
    testImplementation(libs.kotlinx.coroutines.test)
}
