plugins {
    `kotlin-dsl`
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

kotlin {
    jvmToolchain(21)
}

ktlint {
    version.set(libs.versions.ktlint)
}

detekt {
    buildUponDefaultConfig.set(true)
    config.setFrom(file("../config/detekt/detekt.yml"))
}

dependencies {
    implementation(libs.android.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.compose.compiler.gradle.plugin)
    implementation(libs.ktlint.gradle.plugin)
    implementation(libs.detekt.gradle.plugin)
    implementation(libs.ksp.gradle.plugin)
    implementation(libs.room.gradle.plugin)

    testImplementation(gradleTestKit())
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    // Suites that check the app's own files, and the catalogs the strings come from (ADR-0085).
    inputs.files(
        "../app/src/main/res/xml/data_extraction_rules.xml",
        "../contract-pending.json",
        "../../Packages/DadSagaKit/Sources/Localization/Resources/Localizable.xcstrings",
        "../../Widget/Localizable.xcstrings",
        "../strings/Android.xcstrings",
        "../strings/names.json",
        "../../contract/design-tokens.json",
        "../../docs/play/listing/icon.png",
    )
    inputs.dir("../../App/Resources/AppIcon.icon")
    // PlayIconTests writes docs/play/listing/icon.png instead of checking it.
    inputs.property("recordPlayIcon", providers.environmentVariable("DADSAGA_RECORD_PLAY_ICON").orElse(""))
}

gradlePlugin {
    plugins {
        register("root") {
            id = "dadsaga.root"
            implementationClass = "app.dadsaga.buildlogic.RootPlugin"
        }
        register("kotlinJvm") {
            id = "dadsaga.kotlin-jvm"
            implementationClass = "app.dadsaga.buildlogic.KotlinJvmModulePlugin"
        }
        register("androidLibrary") {
            id = "dadsaga.android-library"
            implementationClass = "app.dadsaga.buildlogic.AndroidLibraryModulePlugin"
        }
        register("androidApplication") {
            id = "dadsaga.android-application"
            implementationClass = "app.dadsaga.buildlogic.AndroidApplicationModulePlugin"
        }
        register("strings") {
            id = "dadsaga.strings"
            implementationClass = "app.dadsaga.buildlogic.StringsPlugin"
        }
        register("designTokens") {
            id = "dadsaga.design-tokens"
            implementationClass = "app.dadsaga.buildlogic.DesignTokensPlugin"
        }
        register("launchResources") {
            id = "dadsaga.launch-resources"
            implementationClass = "app.dadsaga.buildlogic.LaunchResourcesPlugin"
        }
        register("compose") {
            id = "dadsaga.compose"
            implementationClass = "app.dadsaga.buildlogic.ComposeModulePlugin"
        }
        register("room") {
            id = "dadsaga.room"
            implementationClass = "app.dadsaga.buildlogic.RoomStorePlugin"
        }
        register("contractReplay") {
            id = "dadsaga.contract-replay"
            implementationClass = "app.dadsaga.buildlogic.ContractReplayPlugin"
        }
    }
}
