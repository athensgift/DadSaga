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
import org.gradle.api.tasks.TaskProvider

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

/**
 * Registered by the root project for every module, whatever the module's build file applies: a module can't leave the
 * rule by skipping the convention plugins. The kind is read from the plugins the module really has.
 */
internal fun Project.registerModuleDependencyCheck(): TaskProvider<CheckModuleDependencies> =
    tasks.register("checkModuleDependencies", CheckModuleDependencies::class.java) {
        group = "verification"
        description = "Checks this module's declared dependencies against the dependency rule."
        val project = this@registerModuleDependencyCheck
        module.set(project.path)
        kind.set(project.provider { project.moduleKind().name })
        declared.set(project.provider { project.declaredDependencies().map(DeclaredDependency::encoded) })
    }

private fun Project.moduleKind(): ModuleKind =
    when {
        pluginManager.hasPlugin("com.android.application") -> ModuleKind.APPLICATION
        plugins.any { it.javaClass.name.startsWith("com.android.") } -> ModuleKind.ANDROID_LIBRARY
        pluginManager.hasPlugin("org.jetbrains.kotlin.jvm") -> ModuleKind.PURE
        else -> ModuleKind.NONE
    }

/**
 * Dependencies on other modules, from every configuration. Libraries and files from what each source set compiles and
 * runs with, whatever configuration declared them; the tools' configurations (ktlint, detekt, the compiler) aren't the
 * module's code. Android modules have no such source sets here, and may use any library.
 */
private fun Project.declaredDependencies(): List<DeclaredDependency> {
    val onProjects =
        configurations.flatMap { configuration ->
            configuration.dependencies
                .filterIsInstance<ProjectDependency>()
                // AGP makes a module's test code depend on the module itself.
                .filter { it.path != path }
                .map { DeclaredDependency.OnProject(configuration.name, it.path) }
        }
    val sourceSets = extensions.findByType(SourceSetContainer::class.java).orEmpty()
    val onLibraries =
        sourceSets.flatMap { sourceSet ->
            val test = sourceSet.name != "main"
            listOf(
                sourceSet.compileClasspathConfigurationName,
                sourceSet.runtimeClasspathConfigurationName,
                sourceSet.annotationProcessorConfigurationName,
            ).mapNotNull(configurations::findByName).flatMap { configuration ->
                configuration.allDependencies.mapNotNull { dependency ->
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
