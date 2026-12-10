package app.dadsaga.buildlogic

import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File

class GenerateLaunchResourcesTests {
    @TempDir
    lateinit var directory: File

    private val output by lazy { directory.resolve("out") }

    private fun task(
        iconDirectory: File = File("../../${AppIconReader.PATH}").canonicalFile,
        tokensJson: String = File("../../${DesignTokensReader.PATH}").readText(),
    ): GenerateLaunchResources {
        val project = ProjectBuilder.builder().withProjectDir(directory).build()
        return project.tasks.register("generateLaunchResources", GenerateLaunchResources::class.java).get().apply {
            icon.set(iconDirectory)
            tokens.set(directory.resolve("design-tokens.json").apply { writeText(tokensJson) })
            outputDirectory.set(output)
        }
    }

    @Test
    fun `given iOS's icon and the tokens, when the task runs, then the icon and both grounds are written`() {
        task().generate()

        val written =
            output
                .walk()
                .filter(File::isFile)
                .map { it.relativeTo(output).invariantSeparatorsPath }
                .toSet()
        assertEquals(
            setOf(
                AppIconResources.ICON,
                AppIconResources.BACKGROUND,
                AppIconResources.FOREGROUND,
                "values/launch_ground.xml",
                "values-night/launch_ground.xml",
            ),
            written,
        )
        assertTrue(output.resolve("values/launch_ground.xml").readText().contains("#F2F2F7"))
        assertTrue(output.resolve("values-night/launch_ground.xml").readText().contains("#000000"))
    }

    @Test
    fun `given an icon or tokens it can't use, when the task runs, then it fails, says which and clears its output`() {
        output.resolve("stale.xml").apply { parentFile.mkdirs() }.writeText("stale")
        val broken = directory.resolve("Broken.icon").apply { mkdirs() }
        broken.resolve("icon.json").writeText("""{"fill": {}, "groups": [], "opacity": 1}""")

        val icon = assertThrows<GradleException> { task(iconDirectory = broken).generate() }
        val tokens = assertThrows<GradleException> { task(tokensJson = "{}").generate() }

        assertTrue(icon.message.orEmpty().contains("icon.json has opacity"), icon.message)
        assertTrue(tokens.message.orEmpty().contains("no \"ground\" group"), tokens.message)
        assertFalse(output.resolve("stale.xml").exists())
    }
}
