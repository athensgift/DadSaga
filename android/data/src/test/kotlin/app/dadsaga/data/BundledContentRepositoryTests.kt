package app.dadsaga.data

import app.dadsaga.application.StubError
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadAppearance
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger

/**
 * The real bundled content, read from the Swift core's folder through this module's Java resources. The name is the
 * Swift suite's: [BundledContentLoader] reads it, and [BundledContentRepository] keeps what it read.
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

    @Test
    fun `given two calls, one after the other and at the same time, when fetching, then the catalog is loaded once`() =
        runTest {
            val loads = AtomicInteger(0)
            val loaded = BundledContentLoader.load()
            val repository = BundledContentRepository { loaded.also { loads.incrementAndGet() } }

            val together = List(2) { async { repository.fetchCatalog() } }.awaitAll()
            val after = repository.fetchCatalog()

            assertEquals(1, loads.get())
            together.forEach { assertSame(loaded, it) }
            assertSame(loaded, after)
        }

    @Test
    fun `given a load that throws, when fetching again, then it loads again`() =
        runTest {
            val loaded = BundledContentLoader.load()
            val results = ArrayDeque<() -> ContentCatalog>(listOf({ throw StubError() }, { loaded }))
            val repository = BundledContentRepository { results.removeFirst()() }

            assertTrue(runCatching { repository.fetchCatalog() }.exceptionOrNull() is StubError)
            assertSame(loaded, repository.fetchCatalog())
        }
}
