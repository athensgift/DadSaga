package app.dadsaga.data.settings

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.UUID

/**
 * The Swift core's `SagaOfferRepositoryTests` over a real DataStore file, and Kotlin's own cases for what a file can
 * hold that `UserDefaults` can't (ADR-0089 §7).
 */
class SagaOfferRepositoryTests {
    @TempDir
    lateinit var directory: File

    private val bench by lazy {
        SettingsFileBench(directory.resolve("datastore/${DataStoreSagaOfferRepository.FILE_NAME}"))
    }

    @AfterEach
    fun close() = runTest { bench.close() }

    private suspend fun makeRepository() = DataStoreSagaOfferRepository(bench.open())

    @Test
    fun `given nothing answered, when reading, then no occasion is answered`() =
        runTest {
            assertEquals(emptySet<String>(), makeRepository().answeredOccasionIDs())
        }

    @Test
    fun `given two answered occasions, when a new repository reads them, then both come back with their ids intact`() =
        runTest {
            val birthday = "${UUID.randomUUID().uuidString}/birthday/2"
            val world = "${UUID.randomUUID().uuidString}/world/w1-newborn.cave"
            makeRepository().markAnswered(birthday)
            makeRepository().markAnswered(world)
            makeRepository().markAnswered(birthday)

            assertEquals(setOf(birthday, world), makeRepository().answeredOccasionIDs())
            assertEquals(
                mapOf("sagaOffer.answered.$birthday" to true, "sagaOffer.answered.$world" to true),
                bench.stored(),
            )
        }

    @Test
    fun `given forty answers saved at the same moment, when reading, then every one is kept`() =
        runTest {
            val repository = makeRepository()
            val ids = (1..40).map { "child/birthday/$it" }

            withContext(Dispatchers.Default) { ids.forEach { launch { repository.markAnswered(it) } } }

            assertEquals(ids.toSet(), repository.answeredOccasionIDs())
        }

    @Test
    fun `given two children's answers, when one is forgotten, then only the other's are left, after a relaunch too`() =
        runTest {
            val gone = UUID.randomUUID().uuidString
            val stays = UUID.randomUUID().uuidString
            val kept = setOf("$stays/birthday/1", "$stays/world/w1")
            (kept + setOf("$gone/birthday/2", "$gone/world/w2")).forEach { makeRepository().markAnswered(it) }

            makeRepository().forget(UUID.fromString(gone))

            assertEquals(kept, makeRepository().answeredOccasionIDs())
        }

    /** The other ports' files are beside this one here, where Swift keeps them all in the same defaults. */
    @Test
    fun `given answers and the film sheet's choices, when deleting all answers, then the choices stay`() =
        runTest {
            val choicesBench =
                SettingsFileBench(directory.resolve("datastore/${DataStoreSagaFilmChoicesRepository.FILE_NAME}"))
            val choices = DataStoreSagaFilmChoicesRepository(choicesBench.open())
            choices.setShowsDates(false)
            choices.setSoundtrackID("music-box-lullaby")
            makeRepository().markAnswered("child/birthday/1")
            makeRepository().markAnswered("child/world/w1")

            makeRepository().deleteAll()

            assertEquals(emptyMap<String, Any>(), bench.stored())
            val reopened = DataStoreSagaFilmChoicesRepository(choicesBench.open())
            assertFalse(reopened.showsDates())
            assertEquals("music-box-lullaby", reopened.soundtrackID())
            choicesBench.close()
        }

    /** Kotlin only: an import's one write (ADR-0091 §7), however many answers its copy holds. */
    @Test
    fun `given answers, when an import replaces them, then only the copy's are left, after a relaunch too`() =
        runTest {
            makeRepository().markAnswered("aris/birthday/3")
            makeRepository().markAnswered("lena/birthday/1")
            val copied = setOf("lena/birthday/1", "lena/world/w2") + (1..20_000).map { "child/birthday/$it" }

            makeRepository().replaceAll(copied)
            assertEquals(copied, makeRepository().answeredOccasionIDs())

            makeRepository().replaceAll(emptySet())
            assertEquals(emptyMap<String, Any>(), bench.stored())
        }

    /** Kotlin only. Ids are compared as written, as the Swift core's keys are. */
    @Test
    fun `given two ids that differ only in case, when the child is forgotten, then only the app's own id goes`() =
        runTest {
            val child = UUID.randomUUID()
            val lowercase = "$child/birthday/1"
            makeRepository().markAnswered("${child.uuidString}/birthday/1")
            makeRepository().markAnswered(lowercase)
            assertEquals(2, makeRepository().answeredOccasionIDs().size)

            makeRepository().forget(child)

            assertEquals(setOf(lowercase), makeRepository().answeredOccasionIDs())
        }

    /** Kotlin only: a damaged file would fail every later write too, were it not replaced. */
    @Test
    fun `given a damaged file, when reading, then nothing is answered, and an answer after it is kept`() =
        runTest {
            bench.damage()

            assertEquals(emptySet<String>(), makeRepository().answeredOccasionIDs())
            makeRepository().markAnswered("child/birthday/1")
            assertEquals(setOf("child/birthday/1"), makeRepository().answeredOccasionIDs())
        }

    /** Kotlin only: as Swift's `bool(forKey:)`, only `true` is an answer. */
    @Test
    fun `given a false, a text and another port's key, when reading, then none is an answer`() =
        runTest {
            bench.seed {
                it[booleanPreferencesKey("sagaOffer.answered.child/birthday/1")] = false
                it[stringPreferencesKey("sagaOffer.answered.child/birthday/2")] = "later"
                it[booleanPreferencesKey("another")] = true
            }

            assertEquals(emptySet<String>(), makeRepository().answeredOccasionIDs())
        }

    /** Kotlin only: the port never throws (ADR-0087 §1), even where no file can be written. */
    @Test
    fun `given a folder that can't hold the file, when writing and reading, then nothing throws`() =
        runTest {
            val blocker = directory.resolve("blocked")
            blocker.writeText("a file, not a folder")
            val unusable = SettingsFileBench(blocker.resolve(DataStoreSagaOfferRepository.FILE_NAME))
            val repository = DataStoreSagaOfferRepository(unusable.open())

            repository.markAnswered("child/birthday/1")
            repository.forget(UUID.randomUUID())
            repository.replaceAll(setOf("child/birthday/1"))
            repository.deleteAll()

            assertEquals(emptySet<String>(), repository.answeredOccasionIDs())
            unusable.close()
        }
}
