package app.dadsaga.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * What Android draws of `:app` before its code runs: the launcher icon, from iOS's (ADR-0025), and the ground of the
 * splash and the window, `ground.background` of `contract/design-tokens.json` (ADR-0086), light and dark.
 */
@CacheableTask
abstract class GenerateLaunchResources : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val icon: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val tokens: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val output = outputDirectory.get().asFile
        output.deleteRecursively()
        val files =
            try {
                AppIconResources.write(AppIconReader.read(icon.get().asFile))
            } catch (refused: IllegalArgumentException) {
                throw GradleException("Android's icon, from ${AppIconReader.PATH}:\n  ${refused.message}", refused)
            }
        (files + grounds()).forEach { (path, text) ->
            output.resolve(path).apply { parentFile.mkdirs() }.writeText(text)
        }
    }

    private fun grounds(): Map<String, String> {
        val reading = DesignTokensReader.read(tokens.get().asFile.readText())
        val ground =
            reading.groups
                .find { it.objectName == "DSGround" }
                ?.members
                ?.get("background")
        if (ground !is DesignToken.Pair) {
            throw GradleException(
                (listOf("Android's launch ground (ADR-0086):") + reading.violations).joinToString("\n  "),
            )
        }
        return mapOf("values" to ground.light, "values-night" to ground.dark).entries.associate { (folder, rgb) ->
            "$folder/launch_ground.xml" to
                """
                <?xml version="1.0" encoding="utf-8"?>
                <resources>
                    <color name="launch_ground">${AppIconResources.color(rgb)}</color>
                </resources>

                """.trimIndent()
        }
    }
}
