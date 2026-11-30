package app.dadsaga.buildlogic

import androidx.room3.gradle.RoomExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.Sync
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

            // Only the host's library, out of the JVM jar: the Android classes the tests run are the app's own.
            val osName = System.getProperty("os.name")
            val osArch = System.getProperty("os.arch")
            val fileName = HostSqlite.fileName(osName)
            val folder = HostSqlite.folder(osName, osArch)
            val hostJar =
                configurations
                    .detachedConfiguration(
                        dependencies.create(catalog.findLibrary("sqlite-bundled-jvm").get().get()),
                    ).apply { isTransitive = false }
            val hostSqlite =
                tasks.register("hostSqlite", Sync::class.java) {
                    description = "Copies SQLite's library for this machine out of sqlite-bundled-jvm, for the tests."
                    from({ hostJar.map { zipTree(it) } }) {
                        include("natives/$folder/$fileName")
                        eachFile { path = name }
                        includeEmptyDirs = false
                    }
                    into(layout.buildDirectory.dir("hostSqlite"))
                }
            val hostDirectory = layout.buildDirectory.dir("hostSqlite")
            tasks.withType(Test::class.java).configureEach {
                dependsOn(hostSqlite)
                val committedSchemas = inputs.files(fileTree(schemas))
                committedSchemas.withPropertyName("roomSchemas").withPathSensitivity(PathSensitivity.RELATIVE)
                systemProperty(HostSqlite.PATH_PROPERTY, hostDirectory.get().asFile.path)
                systemProperty(HostSqlite.NAME_PROPERTY, fileName)
                systemProperty(SCHEMAS_PROPERTY, schemas.asFile.path)
            }
        }
    }

    companion object {
        /** Where the tests find the committed schema, to compare the store's identity with it. */
        const val SCHEMAS_PROPERTY = "dadsaga.room.schemas"
    }
}
