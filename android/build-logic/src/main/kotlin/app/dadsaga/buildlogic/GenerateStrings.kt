package app.dadsaga.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * `:localization`'s resources, generated from the catalogs under the names of `names.json` (ADR-0085 §2), and its
 * typed `Strings` accessors over them (ADR-0096 §2).
 */
@CacheableTask
abstract class GenerateStrings : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val localizationCatalog: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val widgetCatalog: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val androidCatalog: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val names: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val kotlinDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val catalogs =
            mapOf(
                StringCatalogId.LOCALIZATION to localizationCatalog,
                StringCatalogId.WIDGET to widgetCatalog,
                StringCatalogId.ANDROID to androidCatalog,
            )
        val readings = catalogs.map { (id, file) -> StringCatalogReader.read(id, file.get().asFile.readText()) }
        val generation = AndroidStrings.generate(readings, names.get().asFile.readText())
        val output = outputDirectory.get().asFile
        val kotlin = kotlinDirectory.get().asFile
        output.deleteRecursively()
        kotlin.deleteRecursively()
        if (generation.violations.isNotEmpty()) {
            val suggested = temporaryDir.resolve("names-suggested.json")
            suggested.writeText(StringNames.json(generation.suggestedNames))
            val hint =
                listOf("names.json with a suggested name for every key that has none: $suggested")
                    .takeIf { generation.violations.any { it.startsWith("no name for") } }
                    .orEmpty()
            throw GradleException(
                (listOf("Android's UI strings (ADR-0085):") + generation.violations + hint).joinToString("\n  "),
            )
        }
        generation.files.forEach { (path, text) ->
            output.resolve(path).apply { parentFile.mkdirs() }.writeText(text)
        }
        generation.kotlin.forEach { (path, text) ->
            kotlin.resolve(path).apply { parentFile.mkdirs() }.writeText(text)
        }
    }
}

/** No module writes a string by hand: every one comes from a catalog (ADR-0085 §2). */
abstract class CheckStringResources : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val valuesFiles: ConfigurableFileCollection

    @get:Internal
    abstract val gradleRoot: DirectoryProperty

    @TaskAction
    fun check() {
        val root = gradleRoot.get().asFile
        val files = valuesFiles.files.associate { it.relativeTo(root).path to it.readText() }
        val violations = StringRules.strayViolations(files)
        if (violations.isNotEmpty()) throw GradleException(violations.joinToString("\n"))
    }
}

/**
 * The three catalogs and `names.json` as `:app`'s instrumented test assets, for the read-back of every name (ADR-0096
 * §10). Two catalogs are both `Localizable.xcstrings`, so each is named by its id: `<id>.xcstrings`. Not cached: a copy
 * costs what the cache would.
 */
abstract class StringCatalogsForTests : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val localizationCatalog: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val widgetCatalog: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val androidCatalog: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val names: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun copy() {
        val output = outputDirectory.get().asFile
        output.deleteRecursively()
        output.mkdirs()
        mapOf(
            StringCatalogId.LOCALIZATION to localizationCatalog,
            StringCatalogId.WIDGET to widgetCatalog,
            StringCatalogId.ANDROID to androidCatalog,
        ).forEach { (id, file) -> file.get().asFile.copyTo(output.resolve("${id.id}.xcstrings")) }
        names.get().asFile.copyTo(output.resolve(NAMES))
    }

    companion object {
        const val NAMES = "names.json"
    }
}
