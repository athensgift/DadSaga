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
    data class Module(
        val kind: ModuleKind,
        val mayDependOn: Set<String>,
    )

    val modules: Map<String, Module> =
        mapOf(
            ":domain" to Module(ModuleKind.PURE, emptySet()),
            ":application" to Module(ModuleKind.PURE, setOf(":domain")),
            ":data" to Module(ModuleKind.ANDROID_LIBRARY, setOf(":application", ":domain")),
            ":designsystem" to Module(ModuleKind.ANDROID_LIBRARY, emptySet()),
            // The twin of iOS's Localization target: the generated strings only (ADR-0085 §2).
            ":localization" to Module(ModuleKind.ANDROID_LIBRARY, emptySet()),
            ":heroart" to Module(ModuleKind.ANDROID_LIBRARY, setOf(":designsystem")),
            ":filmkit" to Module(ModuleKind.ANDROID_LIBRARY, emptySet()),
            ":presentation" to
                Module(
                    ModuleKind.ANDROID_LIBRARY,
                    setOf(":application", ":domain", ":designsystem", ":localization", ":heroart", ":filmkit"),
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
                "$module may not depend on ${dependency.path} (${dependency.configuration})."
                    .takeIf { dependency.path !in rule.mayDependOn }
            }

            is DeclaredDependency.OnLibrary -> {
                val allowed = if (dependency.test) pureTestLibraries else pureMainLibraries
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
