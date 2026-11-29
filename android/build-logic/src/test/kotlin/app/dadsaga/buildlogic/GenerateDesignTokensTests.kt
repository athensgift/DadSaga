package app.dadsaga.buildlogic

import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File

class GenerateDesignTokensTests {
    @TempDir
    lateinit var directory: File

    private fun task(json: String): Pair<GenerateDesignTokens, File> {
        val project = ProjectBuilder.builder().withProjectDir(directory).build()
        val output = directory.resolve("out")
        val task =
            project.tasks.register("generateDesignTokens", GenerateDesignTokens::class.java).get().apply {
                tokens.set(directory.resolve("design-tokens.json").apply { writeText(json) })
                outputDirectory.set(output)
            }
        return task to output
    }

    @Test
    fun `given the recorded contract, when the task runs, then DesignTokens kt is written`() {
        val (task, output) = task(File("../../${DesignTokensReader.PATH}").readText())

        task.generate()

        val kotlin = output.resolve(DesignTokensKotlin.FILE).readText()
        assertTrue(kotlin.contains("object DSTint {"), kotlin)
        assertTrue(kotlin.contains("val xp: ColorPair = ColorPair(light = 0x046C4E, dark = 0x34D399)"), kotlin)
    }

    @Test
    fun `given a broken file, when the task runs, then it fails, names the ADR and clears its output`() {
        val (task, output) = task("{}")
        output.resolve("stale.kt").apply { parentFile.mkdirs() }.writeText("stale")

        val failure = assertThrows<GradleException> { task.generate() }

        assertTrue(failure.message.orEmpty().contains("Android's design tokens (ADR-0086):"), failure.message)
        assertTrue(failure.message.orEmpty().contains("no \"tint\" group"), failure.message)
        assertFalse(output.resolve("stale.kt").exists())
    }
}
