package app.dadsaga.buildlogic

import androidx.room3.gradle.RoomExtension
import com.android.build.api.variant.HasUnitTest
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.testing.Test

/**
 * `:data`'s saga database (ADR-0088 §1): Room 3 through KSP on the bundled SQLite, its schema exported into the
 * module's `schemas` folder and committed (§6), and the unit tests run on the host's build of the same SQLite (§8).
 */
class RoomStorePlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.run {
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("androidx.room3")
            val schemas = layout.projectDirectory.dir("schemas")
            extensions.configure(RoomExtension::class.java) { schemaDirectory(schemas) }

            val catalog = extensions.getByType(VersionCatalogsExtension::class.java).named("libs")
            dependencies.add("implementation", catalog.findLibrary("room-runtime").get())
            dependencies.add("implementation", catalog.findLibrary("sqlite-bundled").get())
            dependencies.add("ksp", catalog.findLibrary("room-compiler").get())

            // Only the host's library, out of the JVM jar, at the catalog's version: the Android classes the tests run
            // are the app's own. The host is read when the tests run, so a build that runs none works on any machine.
            val hostJar =
                configurations
                    .detachedConfiguration(
                        dependencies.create(catalog.findLibrary("sqlite-bundled-jvm").get().get()),
                    ).apply { isTransitive = false }
            val hostDirectory = layout.buildDirectory.dir("hostSqlite")
            val hostSqlite =
                tasks.register("hostSqlite", Sync::class.java) {
                    description = "Copies SQLite's library for this machine out of sqlite-bundled-jvm, for the tests."
                    from({ hostJar.map { zipTree(it) } }) {
                        include { it.path == HostSqlite.pathInJar() }
                        eachFile { path = name }
                        includeEmptyDirs = false
                    }
                    into(hostDirectory)
                }
            tasks.withType(Test::class.java).configureEach {
                dependsOn(hostSqlite)
                val committedSchemas = inputs.files(fileTree(schemas))
                committedSchemas.withPropertyName("roomSchemas").withPathSensitivity(PathSensitivity.RELATIVE)
                systemProperty(HostSqlite.PATH_PROPERTY, hostDirectory.get().asFile.path)
                systemProperty(SCHEMAS_PROPERTY, schemas.asFile.path)
                doFirst { systemProperty(HostSqlite.NAME_PROPERTY, HostSqlite.fileName()) }
            }

            // The app's androidx.sqlite and the tests' host library are the catalog's version. androidx moves the
            // group together, so a Room that needs a newer SQLite fails here until the catalog follows.
            val sqliteVersion = catalog.findVersion("sqlite").get().requiredVersion
            extensions.getByType(LibraryAndroidComponentsExtension::class.java).onVariants { variant ->
                val unitTest = (variant as? HasUnitTest)?.unitTest ?: return@onVariants
                val name = variant.name.replaceFirstChar { it.uppercase() }
                val check =
                    tasks.register("checkSqliteVersion$name", CheckSqliteVersion::class.java) {
                        group = "verification"
                        description = "Checks that every androidx.sqlite artifact is at the catalog's version."
                        expected.set(sqliteVersion)
                        resolved.set(
                            unitTest.runtimeConfiguration.incoming.resolutionResult.rootComponent
                                .map { SqliteVersions.resolved(it) },
                        )
                    }
                hostSqlite.configure { dependsOn(check) }
                tasks.named("check") { dependsOn(check) }
            }
        }
    }

    companion object {
        /** Where the tests find the committed schema, to compare the store's identity with it. */
        const val SCHEMAS_PROPERTY = "dadsaga.room.schemas"
    }
}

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
