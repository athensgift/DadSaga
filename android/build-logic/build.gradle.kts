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
    implementation(libs.ktlint.gradle.plugin)
    implementation(libs.detekt.gradle.plugin)

    testImplementation(gradleTestKit())
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    // Two suites check the app's own files.
    inputs.files("../app/src/main/res/xml/data_extraction_rules.xml", "../contract-pending.json")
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
        register("contractReplay") {
            id = "dadsaga.contract-replay"
            implementationClass = "app.dadsaga.buildlogic.ContractReplayPlugin"
        }
    }
}
