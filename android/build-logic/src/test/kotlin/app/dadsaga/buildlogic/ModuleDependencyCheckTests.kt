package app.dadsaga.buildlogic

import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** The Gradle half of the dependency rule: what the root project reads from a module's real build file. */
class ModuleDependencyCheckTests {
    @TempDir
    lateinit var root: File

    private fun runner(domainBuildFile: String): GradleRunner {
        root.resolve("settings.gradle.kts").writeText(
            """
            dependencyResolutionManagement { repositories { mavenCentral() } }
            include(":domain")
            """.trimIndent(),
        )
        root.resolve("build.gradle.kts").writeText("""plugins { id("dadsaga.root") }""")
        root.resolve("domain").mkdirs()
        root.resolve("domain/build.gradle.kts").writeText(domainBuildFile)
        return GradleRunner
            .create()
            .withProjectDir(root)
            .withPluginClasspath()
            .withArguments(":domain:checkModuleDependencies")
    }

    private fun build(domainBuildFile: String): String = runner(domainBuildFile).build().output

    private fun buildAndFail(domainBuildFile: String): String = runner(domainBuildFile).buildAndFail().output

    @Test
    fun `given the domain with the Kotlin plugin and no dependency, when checked, then it passes`() {
        val output = build("""plugins { id("org.jetbrains.kotlin.jvm") }""")

        assertTrue(output.contains("BUILD SUCCESSFUL"), output)
    }

    @Test
    fun `given the domain skipping the convention plugin with a library, when checked, then it is refused`() {
        val output =
            buildAndFail(
                """
                plugins { id("org.jetbrains.kotlin.jvm") }
                dependencies { implementation("com.squareup.okio:okio:3.9.0") }
                """.trimIndent(),
            )

        assertTrue(output.contains(":domain is pure Kotlin/JVM and may not use com.squareup.okio:okio"), output)
    }

    @Test
    fun `given a library declared on a configuration of its own, when checked, then it is refused`() {
        val output =
            buildAndFail(
                """
                plugins { id("org.jetbrains.kotlin.jvm") }
                val extra = configurations.create("extra")
                configurations.implementation { extendsFrom(extra) }
                dependencies { extra("com.squareup.okio:okio:3.9.0") }
                """.trimIndent(),
            )

        assertTrue(output.contains("may not use com.squareup.okio:okio"), output)
    }

    @Test
    fun `given the domain with no Kotlin plugin, when checked, then it is refused`() {
        val output = buildAndFail("")

        assertTrue(output.contains(":domain is PURE in ModuleRules but its plugins make it NONE"), output)
    }
}
