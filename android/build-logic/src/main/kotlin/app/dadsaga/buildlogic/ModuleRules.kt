package app.dadsaga.buildlogic

/** What a module is, read from the plugins it applies. [NONE] applies neither Kotlin/JVM nor an Android plugin. */
enum class ModuleKind { PURE, ANDROID_LIBRARY, APPLICATION, NONE }

/**
 * The dependency rule, by module (ADR-0007, ADR-0084 §2). It mirrors the targets of
 * `Packages/DadSagaKit/Package.swift`.
 *
 * `:domain` and `:application` are pure Kotlin/JVM: they apply no Android plugin, and may declare only the libraries
 * listed here. A new module, or a new arrow between two, is a change to this table.
 */
object ModuleRules {
    /**
     * [mayTestWith] are the modules this one's tests may use, and only its tests (`test…`, `androidTest…`,
     * `testFixtures…`). A [testSupport] module is test code itself (ADR-0093 §6): pure, its main code may use the
     * test libraries and kotlinx-serialization's JSON.
     */
    data class Module(
        val kind: ModuleKind,
        val mayDependOn: Set<String>,
        val mayTestWith: Set<String> = emptySet(),
        val testSupport: Boolean = false,
    )

    val modules: Map<String, Module> =
        mapOf(
            ":domain" to Module(ModuleKind.PURE, emptySet()),
            ":application" to Module(ModuleKind.PURE, setOf(":domain")),
            ":data" to
                Module(
                    ModuleKind.ANDROID_LIBRARY,
                    setOf(":application", ":domain"),
                    // The film's timing golden counts its fades with `:filmkit`'s clips (ADR-0118 §5).
                    mayTestWith = setOf(CONTRACT_REPLAY, ":filmkit"),
                ),
            ":designsystem" to Module(ModuleKind.ANDROID_LIBRARY, emptySet()),
            // The twin of iOS's Localization target: the generated strings, their `Strings` and `LocalizedText`
            // (ADR-0085 §2, ADR-0096 §2), and the domain's names in them, such as a skill's (ADR-0114 §2).
            ":localization" to Module(ModuleKind.ANDROID_LIBRARY, setOf(":domain")),
            ":heroart" to
                Module(ModuleKind.ANDROID_LIBRARY, setOf(":designsystem"), mayTestWith = setOf(CONTRACT_REPLAY)),
            // The contract's harness, iOS's ContractTestSupport (ADR-0093 §6).
            CONTRACT_REPLAY to Module(ModuleKind.PURE, emptySet(), testSupport = true),
            ":filmkit" to Module(ModuleKind.ANDROID_LIBRARY, emptySet()),
            ":presentation" to
                Module(
                    ModuleKind.ANDROID_LIBRARY,
                    setOf(":application", ":domain", ":designsystem", ":localization", ":heroart", ":filmkit"),
                    // The film camera's golden (ADR-0122 §2), and the platform's face detector under the film measured
                    // on a phone, in the test's own package (ADR-0122 §8).
                    mayTestWith = setOf(CONTRACT_REPLAY, ":data"),
                ),
            ":widget" to
                Module(ModuleKind.ANDROID_LIBRARY, setOf(":application", ":domain", ":designsystem", ":localization")),
            ":app" to
                Module(
                    ModuleKind.APPLICATION,
                    setOf(
                        ":domain",
                        ":application",
                        ":data",
                        ":designsystem",
                        ":localization",
                        ":heroart",
                        ":filmkit",
                        ":presentation",
                        ":widget",
                    ),
                ),
        )

    const val CONTRACT_REPLAY = ":contractreplay"

    val pureMainLibraries: Set<String> =
        setOf(
            "org.jetbrains.kotlin:kotlin-stdlib",
            "org.jetbrains.kotlinx:kotlinx-coroutines-core",
        )

    val pureTestLibraries: Set<String> =
        pureMainLibraries +
            setOf(
                "org.jetbrains.kotlin:kotlin-test",
                "org.jetbrains.kotlinx:kotlinx-coroutines-test",
                "org.junit:junit-bom",
                "org.junit.jupiter:junit-jupiter",
                "org.junit.platform:junit-platform-launcher",
            )

    /** What a test-support module's main code may use: it is test code. */
    val testSupportLibraries: Set<String> = pureTestLibraries + "org.jetbrains.kotlinx:kotlinx-serialization-json"

    /** A configuration that only tests compile or run with. */
    fun isTestConfiguration(configuration: String): Boolean =
        configuration.startsWith("test") || configuration.startsWith("androidTest")

    fun violations(
        module: String,
        kind: ModuleKind,
        declared: List<DeclaredDependency>,
    ): List<String> {
        val rule = modules[module] ?: return listOf("$module is not in ModuleRules: add it with what it may depend on.")
        val wrongKind =
            listOfNotNull(
                "$module is ${rule.kind} in ModuleRules but its plugins make it $kind.".takeIf { rule.kind != kind },
            )
        return wrongKind + declared.mapNotNull { violation(module, rule, it) }.distinct()
    }

    /** The modules `settings.gradle.kts` includes against the table's. */
    fun moduleListViolations(included: Set<String>): List<String> =
        (included - modules.keys).map { "$it is included in settings.gradle.kts but is not in ModuleRules." } +
            (modules.keys - included).map { "$it is in ModuleRules but settings.gradle.kts does not include it." }

    private fun violation(
        module: String,
        rule: Module,
        dependency: DeclaredDependency,
    ): String? =
        when (dependency) {
            is DeclaredDependency.OnProject -> {
                val allowed =
                    dependency.path in rule.mayDependOn ||
                        (dependency.path in rule.mayTestWith && isTestConfiguration(dependency.configuration))
                "$module may not depend on ${dependency.path} (${dependency.configuration})."
                    .takeUnless { allowed }
            }

            is DeclaredDependency.OnLibrary -> {
                val allowed =
                    when {
                        rule.testSupport -> testSupportLibraries
                        dependency.test -> pureTestLibraries
                        else -> pureMainLibraries
                    }
                "$module is pure Kotlin/JVM and may not use ${dependency.module} (${dependency.configuration})."
                    .takeIf { rule.kind == ModuleKind.PURE && dependency.module !in allowed }
            }

            is DeclaredDependency.OnFiles -> {
                "$module is pure Kotlin/JVM and may not depend on files (${dependency.configuration})."
                    .takeIf { rule.kind == ModuleKind.PURE }
            }
        }
}

/** One dependency as a build file declares it. `encoded` is what the Gradle task takes as its input. */
sealed interface DeclaredDependency {
    val configuration: String

    data class OnProject(
        override val configuration: String,
        val path: String,
    ) : DeclaredDependency

    data class OnLibrary(
        override val configuration: String,
        val test: Boolean,
        val module: String,
    ) : DeclaredDependency

    data class OnFiles(
        override val configuration: String,
    ) : DeclaredDependency

    fun encoded(): String =
        when (this) {
            is OnProject -> "project $configuration $path"
            is OnLibrary -> "library $configuration $test $module"
            is OnFiles -> "files $configuration"
        }

    companion object {
        fun decode(line: String): DeclaredDependency {
            val parts = line.split(' ')
            val (type, configuration) = parts
            val (first, second) = parts.drop(2) + listOf("", "")
            return when (type) {
                "project" -> OnProject(configuration, first)
                "library" -> OnLibrary(configuration, first.toBoolean(), second)
                else -> OnFiles(configuration)
            }
        }
    }
}
