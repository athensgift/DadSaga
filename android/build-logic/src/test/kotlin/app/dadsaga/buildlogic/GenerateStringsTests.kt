package app.dadsaga.buildlogic

import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File

class GenerateStringsTests {
    @TempDir
    lateinit var directory: File

    private val catalog =
        """
        {"sourceLanguage": "en", "version": "1.0", "strings": {"Save": {"localizations": {
          "el": {"stringUnit": {"state": "translated", "value": "Αποθήκευση"}},
          "en": {"stringUnit": {"state": "translated", "value": "Save"}}}}}}
        """.trimIndent()
    private val empty = """{"sourceLanguage": "en", "version": "1.0", "strings": {}}"""

    private fun task(names: String): Pair<GenerateStrings, File> {
        val project: Project = ProjectBuilder.builder().withProjectDir(directory).build()

        fun file(
            name: String,
            text: String,
        ) = directory.resolve(name).apply { writeText(text) }
        val output = directory.resolve("out")
        val kotlin = directory.resolve("kotlin")
        val task =
            project.tasks.register("generateStrings", GenerateStrings::class.java).get().apply {
                localizationCatalog.set(file("Localizable.xcstrings", catalog))
                widgetCatalog.set(file("Widget.xcstrings", empty))
                androidCatalog.set(file("Android.xcstrings", empty))
                this.names.set(file("names.json", names))
                outputDirectory.set(output)
                kotlinDirectory.set(kotlin)
            }
        return task to output
    }

    @Test
    fun `given named strings, when the task runs, then both files are written`() {
        val (task, output) = task("""[{"name": "save", "catalog": "localization", "key": "Save"}]""")

        task.generate()

        assertTrue(
            output.resolve(AndroidStrings.ENGLISH_FILE).readText().contains("<string name=\"save\">Save</string>"),
        )
        assertTrue(output.resolve(AndroidStrings.GREEK_FILE).readText().contains(">Αποθήκευση</string>"))
        assertTrue(
            directory.resolve("kotlin/${KotlinStrings.FILE}").readText().contains("val save: LocalizedText\n"),
        )
    }

    @Test
    fun `given a key without a name, when the task runs, then it fails, clears its output and suggests`() {
        val (task, output) = task("[]")
        output.resolve("values").mkdirs()
        output.resolve("values/strings.xml").writeText("stale")
        val staleKotlin = directory.resolve("kotlin/${KotlinStrings.FILE}").apply { parentFile.mkdirs() }
        staleKotlin.writeText("stale")

        val failure = assertThrows<GradleException> { task.generate() }

        val suggested = task.temporaryDir.resolve("names-suggested.json")
        assertTrue(failure.message.orEmpty().contains("no name for \"Save\""), failure.message)
        assertTrue(failure.message.orEmpty().contains(suggested.path), failure.message)
        assertEquals(
            StringNames.json(listOf(StringName("save", StringCatalogId.LOCALIZATION, "Save"))),
            suggested.readText(),
        )
        assertFalse(output.resolve("values/strings.xml").exists())
        assertFalse(staleKotlin.exists())
    }

    @Test
    fun `given modules' resource files, when the values pattern matches, then it finds only values files under src`() {
        listOf(
            "app/src/main/res/values/strings.xml",
            "widget/src/debug/res/values-el/plurals.xml",
            "app/src/main/res/xml/data_extraction_rules.xml",
            "app/build/generated/res/values/strings.xml",
            "localization/build/generated/strings/res/values/strings.xml",
        ).forEach { directory.resolve(it).apply { parentFile.mkdirs() }.writeText("<resources/>") }
        val project = ProjectBuilder.builder().withProjectDir(directory).build()

        val matched =
            project
                .fileTree(directory)
                .matching { include(StringRules.VALUES_FILES) }
                .files
                .map { it.relativeTo(directory).path }
                .sorted()

        assertEquals(
            listOf("app/src/main/res/values/strings.xml", "widget/src/debug/res/values-el/plurals.xml"),
            matched,
        )
    }
}
