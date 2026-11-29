package app.dadsaga.data

import app.dadsaga.domain.DadAppearance
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

/**
 * The real bundled content, read from the Swift core's folder through this module's Java resources. The name is the
 * Swift suite's; the repository that will keep the catalog arrives later, and [BundledContentLoader] is what it
 * will call.
 */
class BundledContentRepositoryTests {
    /** Without card counts: a card edit on the Swift side must not need an edit here (ADR-0084 §3). */
    @Test
    fun `given the bundled JSON, when loading, then it decodes, maps and passes validation`() {
        val catalog = BundledContentLoader.load()

        assertFalse(catalog.worlds.isEmpty())
        assertFalse(catalog.quests.isEmpty())
        assertFalse(catalog.bosses.isEmpty())
        assertFalse(catalog.firsts.isEmpty())
        assertFalse(catalog.heroClasses.isEmpty())
        assertFalse(catalog.gear.isEmpty())
        assertFalse(catalog.titles.isEmpty())
        for (part in DadAppearance.Part.entries) {
            assertEquals(
                DadAppearance.optionIDs(part),
                catalog.appearanceOptions.filter { it.part == part }.map { it.id },
                part.rawValue,
            )
        }
    }

    @Test
    fun `given the class path, when looking for each content file, then the nine are there`() {
        val loader = checkNotNull(JsonResourceDataSource::class.java.classLoader)

        for (resource in ContractCatalog.resources) {
            assertNotNull(loader.getResource("$resource.json"), resource)
        }
    }

    @Test
    fun `given the bundled Greek text, when loading, then it is read as UTF-8`() {
        val catalog = BundledContentLoader.load()

        assertEquals(
            listOf("Καθόλου", "Κοντά", "Γεμάτα"),
            catalog.appearanceOptions.filter { it.part == DadAppearance.Part.BEARD }.map { it.title.el },
        )
    }
}
