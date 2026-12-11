import app.dadsaga.buildlogic.StringCatalogId
import app.dadsaga.buildlogic.StringCatalogsForTests
import app.dadsaga.buildlogic.StringNames
import java.util.Properties

plugins {
    id("dadsaga.android-application")
    id("dadsaga.compose")
    id("dadsaga.launch-resources")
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
        // Settings' About and Support (ADR-0109 §6): `project.yml`'s `DadSagaFeedbackAddress` and
        // `DadSagaPrivacyPolicyURL`, the policy in each language. A value left empty or malformed hides its row.
        buildConfigField("String", "FEEDBACK_ADDRESS", "\"hello@dadsaga.app\"")
        buildConfigField("String", "PRIVACY_POLICY_URL_EN", "\"https://dadsaga.app/privacy/\"")
        buildConfigField("String", "PRIVACY_POLICY_URL_EL", "\"https://dadsaga.app/el/privacy/\"")
    }
    // Only English and Greek resources ship, so the libraries' own text (Material's date dialog, the words Compose gives
    // TalkBack) follows the app's two languages, never a third one of the phone's (ADR-0097 §10).
    androidResources.localeFilters += listOf("en", "el")
    // The languages listed for the system's per-app language and Settings' menu (ADR-0109 §5): AGP lists the resources'
    // languages, with `res/resources.properties` naming the default ones English.
    androidResources.generateLocaleConfig = true
    // The copies name the app's version (ADR-0096 §7); Settings shows it, with the links above.
    buildFeatures.buildConfig = true
    // The hero art's reference set, read in place by the debug build's showcase (ADR-0094 §5); the release has none.
    sourceSets.getByName("debug").assets.srcDir(rootDir.resolve("../contract/hero-art/reference"))
    // The demo saga's photos (ADR-0070), read in place by the debug build's demo family for the Play listing's
    // screenshots (docs/play/listing/README.md).
    sourceSets.getByName("debug").assets.srcDir(rootDir.resolve("../docs/demo/photos"))
    // The film's five tracks and their catalog, read where the Swift core keeps them and never copied (ADR-0121 §4).
    // Only the app carries them, as on iOS (ADR-0036 §8). Stored, not deflated: the film's writer opens a track by
    // its file descriptor, which a compressed asset doesn't have.
    sourceSets.getByName("main").assets.srcDir(rootDir.resolve("../Packages/DadSagaKit/Sources/SagaMusic/Resources"))
    androidResources.noCompress += "m4a"

    // The upload key (ADR-0112 §2, docs/RELEASE-android.md): Play App Signing holds the app's key. The keystore's
    // path and alias come from `android/keystore.properties` (git-ignored) or the environment, the password from the
    // environment only. Without all three the release is built unsigned, as CI builds it, with a warning when a
    // release task was asked for and some of the key was named.
    val releaseAsked = gradle.startParameter.taskNames.any { it.contains("Release") }
    val uploadKey =
        UploadKey.read(rootProject.file("keystore.properties"), providers) { if (releaseAsked) logger.warn(it) }
    if (uploadKey != null) {
        signingConfigs.create("upload") {
            storeFile = rootProject.file(uploadKey.storeFile)
            storePassword = uploadKey.password
            keyAlias = uploadKey.alias
            // A PKCS12 keystore, `keytool`'s default, has one password for the store and its key.
            keyPassword = uploadKey.password
        }
    }
    buildTypes.getByName("release") {
        // R8 and the resource shrinker (ADR-0112 §1); each library brings its own keep rules, and the app has none.
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        signingConfig = signingConfigs.findByName("upload")
    }
    // Every phone gets both languages: the dad picks Ελληνικά in the app on an English phone, and Play would otherwise
    // have to fetch the Greek split afterwards (ADR-0112 §1).
    bundle.language.enableSplit = false
}

/** The upload key's keystore, alias and password, or null when any is missing (ADR-0112 §2). */
private data class UploadKey(
    val storeFile: String,
    val alias: String,
    val password: String,
) {
    companion object {
        fun read(
            propertiesFile: File,
            providers: ProviderFactory,
            warn: (String) -> Unit,
        ): UploadKey? {
            val properties = Properties()
            if (propertiesFile.isFile) propertiesFile.inputStream().use(properties::load)

            // An empty value counts as missing.
            fun value(
                property: String?,
                environment: String,
            ) = providers.environmentVariable(environment).orNull?.takeIf { it.isNotBlank() }
                ?: property?.let { properties.getProperty(it) }?.takeIf { it.isNotBlank() }
            val storeFile = value("storeFile", "DADSAGA_UPLOAD_KEYSTORE")
            val alias = value("keyAlias", "DADSAGA_UPLOAD_KEY_ALIAS")
            val password = value(null, "DADSAGA_UPLOAD_KEYSTORE_PASSWORD")
            if (storeFile == null || alias == null || password == null) {
                if (storeFile != null || alias != null || password != null) {
                    warn(
                        "The upload key needs its keystore, alias and DADSAGA_UPLOAD_KEYSTORE_PASSWORD; " +
                            "one is missing, so the release is unsigned (docs/RELEASE-android.md).",
                    )
                }
                return null
            }
            return UploadKey(storeFile, alias, password)
        }
    }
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
    // The app leaving the foreground writes the weekly notes again (ADR-0111 §6); already in the build through Compose,
    // named here at the same version.
    implementation(libs.androidx.lifecycle.process)
    // `FileProvider`, which `SharedFileProvider` is (ADR-0103 §3).
    implementation(libs.androidx.core)
    // Glance runs the widget's updates on it; `DadSagaApplication` configures it, so it starts on first use (ADR-0114 §4).
    implementation(libs.androidx.work.runtime)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.serialization.json)

    // The debug build's showcase (ADR-0092 §7); the release build never has it.
    debugImplementation(libs.compose.foundation)
    debugImplementation(libs.compose.material3)
}
