import app.dadsaga.buildlogic.StringCatalogId
import app.dadsaga.buildlogic.StringCatalogsForTests
import app.dadsaga.buildlogic.StringNames

plugins {
    id("dadsaga.android-application")
    id("dadsaga.compose")
}

android {
    defaultConfig {
        // Permanent once published (ADR-0084 §2).
        applicationId = "app.dadsaga"
        // The shared major.minor with Android's own patch; both change on a release branch only (ADR-0083 §2, §3).
        versionName = "0.1.0"
        versionCode = 1
        // The read-back of every string runs only by hand, on the emulator (ADR-0096 §10); `check` compiles it.
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // Only English and Greek resources ship, so the libraries' own text (Material's date dialog, the words Compose gives
    // TalkBack) follows the app's two languages, never a third one of the phone's (ADR-0097 §10).
    androidResources.localeFilters += listOf("en", "el")
    // The copies name the app's version (ADR-0096 §7).
    buildFeatures.buildConfig = true
    // The hero art's reference set, read in place by the debug build's showcase (ADR-0094 §5); the release has none.
    sourceSets.getByName("debug").assets.srcDir(rootDir.resolve("../contract/hero-art/reference"))
}

// The catalogs and names.json, read by the read-back of every string on the emulator (ADR-0096 §10).
val stringCatalogs =
    tasks.register("stringCatalogsForTests", StringCatalogsForTests::class.java) {
        val gradleRoot = rootProject.layout.projectDirectory
        localizationCatalog.set(gradleRoot.file(StringCatalogId.LOCALIZATION.path))
        widgetCatalog.set(gradleRoot.file(StringCatalogId.WIDGET.path))
        androidCatalog.set(gradleRoot.file(StringCatalogId.ANDROID.path))
        names.set(gradleRoot.file(StringNames.GRADLE_PATH))
        outputDirectory.set(layout.buildDirectory.dir("generated/stringCatalogs/assets"))
    }
androidComponents.onVariants { variant ->
    variant.androidTest?.sources?.assets?.addGeneratedSourceDirectory(
        stringCatalogs,
        StringCatalogsForTests::outputDirectory,
    )
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":application"))
    implementation(project(":data"))
    implementation(project(":designsystem"))
    implementation(project(":localization"))
    implementation(project(":heroart"))
    implementation(project(":filmkit"))
    implementation(project(":presentation"))
    implementation(project(":widget"))
    // The Activity (`setContent`, `enableEdgeToEdge`), the root's view model and the start-up's scope (ADR-0096 §9).
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.kotlinx.coroutines.core)
    // `FileProvider`, which `CameraShotProvider` is (ADR-0103 §3).
    implementation(libs.androidx.core)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.serialization.json)

    // The debug build's showcase (ADR-0092 §7); the release build never has it.
    debugImplementation(libs.compose.foundation)
    debugImplementation(libs.compose.material3)
}
