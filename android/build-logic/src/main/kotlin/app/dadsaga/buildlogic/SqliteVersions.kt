package app.dadsaga.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction

/** The androidx.sqlite artifacts a resolution holds, as `module:version`. */
object SqliteVersions {
    const val GROUP = "androidx.sqlite"

    fun resolved(root: ResolvedComponentResult): Set<String> {
        val seen = mutableSetOf<ResolvedComponentResult>()
        val pending = ArrayDeque(listOf(root))
        while (pending.isNotEmpty()) {
            val component = pending.removeFirst()
            if (!seen.add(component)) continue
            component.dependencies
                .filterIsInstance<ResolvedDependencyResult>()
                .forEach { pending.add(it.selected) }
        }
        return seen
            .mapNotNull { it.moduleVersion }
            .filter { it.group == GROUP }
            .map { "${it.name}:${it.version}" }
            .toSet()
    }

    /** The resolved artifacts whose version isn't [expected]. */
    fun mismatches(
        expected: String,
        resolved: Set<String>,
    ): List<String> = resolved.filter { it.substringAfterLast(':') != expected }.sorted()
}

abstract class CheckSqliteVersion : DefaultTask() {
    @get:Input
    abstract val expected: Property<String>

    @get:Input
    abstract val resolved: SetProperty<String>

    @TaskAction
    fun check() {
        val wrong = SqliteVersions.mismatches(expected.get(), resolved.get())
        if (wrong.isNotEmpty()) {
            throw GradleException(
                "androidx.sqlite resolves to ${wrong.joinToString()}, not the catalog's ${expected.get()}: set " +
                    "`sqlite` in libs.versions.toml to it, so the tests run the app's SQLite (ADR-0088 §8).",
            )
        }
    }
}
