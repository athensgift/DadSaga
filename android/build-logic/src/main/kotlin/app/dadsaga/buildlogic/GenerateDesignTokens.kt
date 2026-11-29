package app.dadsaga.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** `:designsystem`'s tokens, generated from `contract/design-tokens.json`, which the Swift tests record (ADR-0086). */
@CacheableTask
abstract class GenerateDesignTokens : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val tokens: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val reading = DesignTokensReader.read(tokens.get().asFile.readText())
        val output = outputDirectory.get().asFile
        output.deleteRecursively()
        if (reading.violations.isNotEmpty()) {
            throw GradleException(
                (listOf("Android's design tokens (ADR-0086):") + reading.violations).joinToString("\n  "),
            )
        }
        output
            .resolve(DesignTokensKotlin.FILE)
            .apply { parentFile.mkdirs() }
            .writeText(DesignTokensKotlin.write(reading.groups))
    }
}
