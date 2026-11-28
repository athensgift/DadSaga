package app.dadsaga.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.FileCollectionDependency
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.TaskAction

/** Fails when the module's build file declares a dependency [ModuleRules] doesn't allow. */
abstract class CheckModuleDependencies : DefaultTask() {
    @get:Input
    abstract val module: Property<String>

    @get:Input
    abstract val kind: Property<String>

    @get:Input
    abstract val declared: ListProperty<String>

    @TaskAction
    fun check() {
        val violations =
            ModuleRules.violations(
                module.get(),
                ModuleKind.valueOf(kind.get()),
                declared.get().map(DeclaredDependency::decode),
            )
        if (violations.isNotEmpty()) {
            throw GradleException(
                (listOf("The dependency rule by module (ADR-0007, ADR-0084 §2) is broken:") + violations)
                    .joinToString("\n  "),
            )
        }
    }
}

internal fun Project.registerModuleDependencyCheck(kind: ModuleKind) {
    val check =
        tasks.register("checkModuleDependencies", CheckModuleDependencies::class.java) {
            group = "verification"
            description = "Checks this module's declared dependencies against the dependency rule."
            module.set(project.path)
            this.kind.set(kind.name)
            val dependencies = project.provider { project.declaredDependencies(kind) }
            declared.set(dependencies.map { it.map(DeclaredDependency::encoded) })
        }
    tasks.named("check") { dependsOn(check) }
}

/**
 * Dependencies on other modules, from every configuration. For a pure module, also the libraries and files of its
 * source sets' own configurations; the tools' configurations (ktlint, detekt, the compiler) aren't the module's code.
 */
private fun Project.declaredDependencies(kind: ModuleKind): List<DeclaredDependency> {
    val onProjects =
        configurations.flatMap { configuration ->
            configuration.dependencies
                .filterIsInstance<ProjectDependency>()
                // AGP makes a module's test code depend on the module itself.
                .filter { it.path != path }
                .map { DeclaredDependency.OnProject(configuration.name, it.path) }
        }
    if (kind != ModuleKind.PURE) return onProjects

    val onLibraries =
        extensions.getByType(SourceSetContainer::class.java).flatMap { sourceSet ->
            val test = sourceSet.name != "main"
            listOf(
                sourceSet.apiConfigurationName,
                sourceSet.implementationConfigurationName,
                sourceSet.compileOnlyConfigurationName,
                sourceSet.compileOnlyApiConfigurationName,
                sourceSet.runtimeOnlyConfigurationName,
                sourceSet.annotationProcessorConfigurationName,
            ).mapNotNull(configurations::findByName).flatMap { configuration ->
                configuration.dependencies.mapNotNull { dependency ->
                    when (dependency) {
                        is ExternalModuleDependency -> {
                            DeclaredDependency.OnLibrary(
                                configuration.name,
                                test,
                                "${dependency.group}:${dependency.name}",
                            )
                        }

                        is FileCollectionDependency -> {
                            DeclaredDependency.OnFiles(configuration.name)
                        }

                        else -> {
                            null
                        }
                    }
                }
            }
        }
    return onProjects + onLibraries
}
