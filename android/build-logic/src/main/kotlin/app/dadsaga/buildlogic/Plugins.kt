package app.dadsaga.buildlogic

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.testing.Test
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension
import org.jlleitschuh.gradle.ktlint.KtlintExtension

/** ADR-0084 §2. Google requires a target of API 36 of new apps and updates. */
private const val MIN_SDK = 33
private const val TARGET_SDK = 36

/** What the code compiles against, apart from the target: Compose 1.13 requires 37.1 (ADR-0092 §1). */
private const val COMPILE_SDK = 37
private const val COMPILE_SDK_MINOR = 1
private const val JDK = 21

/** ktlint and detekt, on every module, under its `check`. */
private fun Project.configureQuality() {
    pluginManager.apply("org.jlleitschuh.gradle.ktlint")
    pluginManager.apply("dev.detekt")
    val catalog = extensions.getByType(VersionCatalogsExtension::class.java).named("libs")
    extensions.configure(KtlintExtension::class.java) {
        version.set(catalog.findVersion("ktlint").get().requiredVersion)
    }
    extensions.configure(DetektExtension::class.java) {
        buildUponDefaultConfig.set(true)
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        // The plain `detekt` task reads `main` and `test` only: the test fixtures are code too (ADR-0087 §6), and so
        // are the instrumented tests (ADR-0089 §6) and the debug build's showcase (ADR-0092 §7).
        source.from("src/testFixtures/kotlin", "src/androidTest/kotlin", "src/debug/kotlin")
    }
}

private fun Project.configureKotlin() {
    extensions.configure(KotlinProjectExtension::class.java) { jvmToolchain(JDK) }
}

/** JUnit 5 for every module's unit tests, at the catalog's version. Android modules run them on the JVM too. */
private fun Project.configureTests() {
    val catalog = extensions.getByType(VersionCatalogsExtension::class.java).named("libs")
    dependencies.add("testImplementation", dependencies.platform(catalog.findLibrary("junit-bom").get()))
    dependencies.add("testImplementation", catalog.findLibrary("junit-jupiter").get())
    dependencies.add("testRuntimeOnly", catalog.findLibrary("junit-platform-launcher").get())
    tasks.withType(Test::class.java).configureEach { useJUnitPlatform() }
}

/** True on CI for an Android release or hotfix branch and for its pull request (ADR-0083 §6). */
private fun Project.androidReleaseRef(): Provider<Boolean> =
    providers
        .environmentVariable("GITHUB_REF")
        .orElse("")
        .zip(providers.environmentVariable("GITHUB_HEAD_REF").orElse("")) { ref, headRef ->
            ContractPending.isAndroidRelease(ref, headRef)
        }

/** `:domain` and `:application`: Kotlin/JVM with no Android plugin, so no Android class can be imported. */
class KotlinJvmModulePlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.run {
            pluginManager.apply("org.jetbrains.kotlin.jvm")
            configureKotlin()
            configureTests()
            configureQuality()
        }
    }
}

class AndroidLibraryModulePlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.run {
            pluginManager.apply("com.android.library")
            extensions.configure(LibraryExtension::class.java) {
                namespace = "app.dadsaga.${target.name}"
                compileSdk { version = release(COMPILE_SDK) { minorApiLevel = COMPILE_SDK_MINOR } }
                defaultConfig.minSdk = MIN_SDK
            }
            configureKotlin()
            configureTests()
            configureQuality()
        }
    }
}

class AndroidApplicationModulePlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.run {
            pluginManager.apply("com.android.application")
            extensions.configure(ApplicationExtension::class.java) {
                namespace = "app.dadsaga"
                compileSdk { version = release(COMPILE_SDK) { minorApiLevel = COMPILE_SDK_MINOR } }
                defaultConfig.minSdk = MIN_SDK
                defaultConfig.targetSdk = TARGET_SDK
            }
            configureKotlin()
            configureTests()
            configureQuality()
            registerReleaseManifestCheck()
        }
    }

    /** The release build is what ships; a debug build may carry tooling components. */
    private fun Project.registerReleaseManifestCheck() {
        val components = extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
        components.onVariants(components.selector().withBuildType("release")) { variant ->
            val check =
                tasks.register("checkMergedManifest", CheckMergedManifest::class.java) {
                    group = "verification"
                    description = "Checks the release build's merged manifest against manifest-allowlist.txt."
                    mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                    allowList.set(layout.projectDirectory.file("manifest-allowlist.txt"))
                    val gradleRootDirectory = rootProject.layout.projectDirectory
                    dataExtractionRules.set(gradleRootDirectory.file(BackupRules.CHECKED_FILE))
                    gradleRoot.set(gradleRootDirectory)
                    backupRulesFiles.from(
                        gradleRootDirectory.asFileTree.matching {
                            include("**/${BackupRules.FILE_NAME}.xml")
                            exclude("**/build/**", "**/.gradle/**")
                        },
                    )
                }
            tasks.named("check") { dependsOn(check) }

            // The SQLite the release build ships is the one the store's tests run (ADR-0088 §8).
            val sqliteVersion =
                extensions
                    .getByType(VersionCatalogsExtension::class.java)
                    .named("libs")
                    .findVersion("sqlite")
                    .get()
                    .requiredVersion
            val sqliteCheck =
                tasks.register("checkSqliteVersion", CheckSqliteVersion::class.java) {
                    group = "verification"
                    description = "Checks that every androidx.sqlite artifact the release build ships is the catalog's."
                    expected.set(sqliteVersion)
                    resolved.set(
                        variant.runtimeConfiguration.incoming.resolutionResult.rootComponent
                            .map { SqliteVersions.resolved(it) },
                    )
                }
            tasks.named("check") { dependsOn(sqliteCheck) }

            // The AAB Play gets is built on the Mac, where no GITHUB_REF says it is a release (ADR-0083 §6): a bundle
            // signed with the upload key is one, and so is any bundle built on CI for a release or hotfix branch. The DSL
            // is final once the variants are made; the variant API can't tell whether a key is set.
            val signed =
                extensions
                    .getByType(ApplicationExtension::class.java)
                    .buildTypes
                    .getByName("release")
                    .signingConfig
                    ?.name == "upload"
            val contractPending =
                tasks.register("checkContractPendingForRelease", CheckContractPending::class.java) {
                    group = "verification"
                    description = "Checks that contract-pending.json is empty before a release bundle is built."
                    pendingList.set(rootProject.layout.projectDirectory.file("contract-pending.json"))
                    releasing.set(androidReleaseRef().map { it || signed })
                }
            // Before the bundle is packaged, so a refused one is never written; `bundleRelease` follows from it.
            val variantName = variant.name.replaceFirstChar(Char::uppercase)
            tasks.named { it == "package${variantName}Bundle" || it == "bundle$variantName" }.configureEach {
                dependsOn(contractPending)
            }
        }
    }
}

/**
 * For a module whose tests replay the contract (ADR-0083 §6, ADR-0084 §3): `contract/` and the pending list are inputs
 * of its tests, so a golden recorded again runs them again, and the tests find both by system property.
 */
class ContractReplayPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.run {
            val contract = rootProject.layout.projectDirectory.dir("../contract")
            val pending = rootProject.layout.projectDirectory.file("contract-pending.json")
            tasks.withType(Test::class.java).configureEach {
                inputs.dir(contract).withPropertyName("contract").withPathSensitivity(PathSensitivity.RELATIVE)
                inputs.file(pending).withPropertyName("contractPending").withPathSensitivity(PathSensitivity.NONE)
                systemProperty(CONTRACT_DIRECTORY_PROPERTY, contract.asFile.canonicalPath)
                systemProperty(CONTRACT_PENDING_PROPERTY, pending.asFile.canonicalPath)
            }
        }
    }

    companion object {
        const val CONTRACT_DIRECTORY_PROPERTY = "dadsaga.contract.directory"
        const val CONTRACT_PENDING_PROPERTY = "dadsaga.contract.pending"
    }
}

/**
 * `:localization` (ADR-0085 §2): its resources are generated from the catalogs, in its build directory, and added to
 * every variant, with the typed `Strings` over them (ADR-0096 §2). Nothing generated is committed, so nothing can
 * drift.
 */
class StringsPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.run {
            val gradleRoot = rootProject.layout.projectDirectory
            val generate =
                tasks.register("generateStrings", GenerateStrings::class.java) {
                    group = "build"
                    description = "Generates values/ and values-el/ from the string catalogs and names.json."
                    localizationCatalog.set(gradleRoot.file(StringCatalogId.LOCALIZATION.path))
                    widgetCatalog.set(gradleRoot.file(StringCatalogId.WIDGET.path))
                    androidCatalog.set(gradleRoot.file(StringCatalogId.ANDROID.path))
                    names.set(gradleRoot.file(StringNames.GRADLE_PATH))
                    outputDirectory.set(layout.buildDirectory.dir("generated/strings/res"))
                    kotlinDirectory.set(layout.buildDirectory.dir("generated/strings/kotlin"))
                }
            extensions.getByType(LibraryAndroidComponentsExtension::class.java).onVariants { variant ->
                val res = checkNotNull(variant.sources.res) { "$path has no Android resources to add the strings to." }
                res.addGeneratedSourceDirectory(generate, GenerateStrings::outputDirectory)
                val kotlin = checkNotNull(variant.sources.kotlin) { "$path has no Kotlin sources to add Strings to." }
                kotlin.addGeneratedSourceDirectory(generate, GenerateStrings::kotlinDirectory)
            }
        }
    }
}

/**
 * `:designsystem` (ADR-0086): its tokens are generated from `contract/design-tokens.json`, which the Swift tests
 * record, in its build directory, and added to every variant. Nothing generated is committed, so nothing can drift.
 */
class DesignTokensPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.run {
            val generate =
                tasks.register("generateDesignTokens", GenerateDesignTokens::class.java) {
                    group = "build"
                    description = "Generates DesignTokens.kt from contract/design-tokens.json."
                    tokens.set(rootProject.layout.projectDirectory.file("../${DesignTokensReader.PATH}"))
                    outputDirectory.set(layout.buildDirectory.dir("generated/designTokens/kotlin"))
                }
            extensions.getByType(LibraryAndroidComponentsExtension::class.java).onVariants { variant ->
                val kotlin =
                    checkNotNull(variant.sources.kotlin) { "$path has no Kotlin sources to add the tokens to." }
                kotlin.addGeneratedSourceDirectory(generate, GenerateDesignTokens::outputDirectory)
            }
        }
    }
}

/**
 * `:app`'s launcher icon and launch ground, generated from iOS's icon and the design tokens in its build directory and
 * added to every variant. Nothing generated is committed, so nothing can drift.
 */
class LaunchResourcesPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.run {
            val repository = rootProject.layout.projectDirectory.dir("..")
            val generate =
                tasks.register("generateLaunchResources", GenerateLaunchResources::class.java) {
                    group = "build"
                    description = "Generates the launcher icon from iOS's and the launch ground from the design tokens."
                    icon.set(repository.dir(AppIconReader.PATH))
                    tokens.set(repository.file(DesignTokensReader.PATH))
                    outputDirectory.set(layout.buildDirectory.dir("generated/launch/res"))
                }
            extensions.getByType(ApplicationAndroidComponentsExtension::class.java).onVariants { variant ->
                val res = checkNotNull(variant.sources.res) { "$path has no Android resources to add the icon to." }
                res.addGeneratedSourceDirectory(generate, GenerateLaunchResources::outputDirectory)
            }
        }
    }
}

/**
 * A module that draws with Compose (ADR-0092 §1): the Compose compiler at Kotlin's version, `buildFeatures.compose`,
 * and the Compose BOM, so the module names its artifacts without versions.
 */
class ComposeModulePlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.run {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            // After the module's Android plugin, whichever order the build file names them in.
            listOf("com.android.library", "com.android.application").forEach { android ->
                pluginManager.withPlugin(android) {
                    extensions.configure(CommonExtension::class.java) { buildFeatures.compose = true }
                }
            }
            val catalog = extensions.getByType(VersionCatalogsExtension::class.java).named("libs")
            // On `api` where the module has one, so a module that exposes Compose's types gives their versions to its
            // users too; every other classpath (debug, test, androidTest) extends it.
            val bom = dependencies.platform(catalog.findLibrary("compose-bom").get())
            pluginManager.withPlugin("com.android.library") { dependencies.add("api", bom) }
            pluginManager.withPlugin("com.android.application") { dependencies.add("implementation", bom) }
        }
    }
}

abstract class CheckModuleList : DefaultTask() {
    @get:Input
    abstract val included: SetProperty<String>

    @TaskAction
    fun check() {
        val violations = ModuleRules.moduleListViolations(included.get())
        if (violations.isNotEmpty()) throw GradleException(violations.joinToString("\n"))
    }
}

/**
 * The root project: `./gradlew check` is every module's `check`, build-logic's own, the dependency rule on every
 * module, the merged-manifest check, the strings, the design tokens and the three checks here.
 */
class RootPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.run {
            pluginManager.apply("base")
            val moduleList =
                tasks.register("checkModuleList", CheckModuleList::class.java) {
                    group = "verification"
                    description = "Checks that settings.gradle.kts includes exactly the modules of ModuleRules."
                    included.set(subprojects.map { it.path })
                }
            val contractPending =
                tasks.register("checkContractPending", CheckContractPending::class.java) {
                    group = "verification"
                    description = "Checks contract-pending.json; on an Android release it must be empty."
                    pendingList.set(layout.projectDirectory.file("contract-pending.json"))
                    releasing.set(androidReleaseRef())
                }
            // Named from here, not by each module, so a module that skips the convention plugins is still checked and
            // a manifest check that goes missing fails the build. build-logic is absent only in its own tests.
            val stringResources =
                tasks.register("checkStringResources", CheckStringResources::class.java) {
                    group = "verification"
                    description = "Checks that no module writes a string resource by hand (ADR-0085 §2)."
                    gradleRoot.set(layout.projectDirectory)
                    valuesFiles.from(
                        layout.projectDirectory.asFileTree.matching {
                            include(StringRules.VALUES_FILES)
                            exclude("**/build/**", "**/.gradle/**")
                        },
                    )
                }
            val moduleDependencies = subprojects.map { it.registerModuleDependencyCheck() }
            val buildLogic = gradle.includedBuilds.filter { it.name == "build-logic" }.map { it.task(":check") }
            tasks.named("check") {
                dependsOn(moduleList, contractPending, moduleDependencies, buildLogic, ":app:checkMergedManifest")
                // The strings, generated from the catalogs, and aapt2 compiling and linking them into the release.
                dependsOn(stringResources, ":localization:generateStrings", ":app:processReleaseResources")
                // The design tokens, generated from the contract (ADR-0086).
                dependsOn(":designsystem:generateDesignTokens")
                // The photo codec's instrumented tests run by hand on the emulator; CI compiles them so they never rot
                // (ADR-0089 §6). So are the design system's components' (ADR-0092 §6) and the hero's renderer's
                // (ADR-0093 §7), the read-back of every string and the root (ADR-0096 §10).
                dependsOn(
                    ":app:compileDebugAndroidTestKotlin",
                    ":data:compileDebugAndroidTestKotlin",
                    ":designsystem:compileDebugAndroidTestKotlin",
                    ":heroart:compileDebugAndroidTestKotlin",
                    ":presentation:compileDebugAndroidTestKotlin",
                )
            }
        }
    }
}
