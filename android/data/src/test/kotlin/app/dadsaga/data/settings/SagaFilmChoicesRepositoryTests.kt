package app.dadsaga.data.settings

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** The Swift core's `SagaFilmChoicesRepositoryTests` over a real DataStore file, and Kotlin's own (ADR-0089 §7). */
class SagaFilmChoicesRepositoryTests {
    @TempDir
    lateinit var directory: File

    private val bench by lazy {
        SettingsFileBench(directory.resolve("datastore/${DataStoreSagaFilmChoicesRepository.FILE_NAME}"))
    }

    @AfterEach
    fun close() = runTest { bench.close() }

    private suspend fun makeRepository() = DataStoreSagaFilmChoicesRepository(bench.open())

    @Test
    fun `given nothing stored, when reading the switch, then films show their dates`() =
        runTest {
            assertTrue(makeRepository().showsDates())
        }

    @Test
    fun `given the switch turned off, when a new repository reads it, then it stays off under its own key`() =
        runTest {
            makeRepository().setShowsDates(false)

            assertFalse(makeRepository().showsDates())
            assertEquals(mapOf("sagaFilm.showsDates" to false), bench.stored())
        }

    @Test
    fun `given nothing stored, when reading the music, then no track is chosen`() =
        runTest {
            assertNull(makeRepository().soundtrackID())
        }

    @Test
    fun `given a track chosen, when a new repository reads it, then it is kept under its own key, dates untouched`() =
        runTest {
            makeRepository().setSoundtrackID("music-box-lullaby")

            assertEquals("music-box-lullaby", makeRepository().soundtrackID())
            assertEquals(mapOf("sagaFilm.soundtrackID" to "music-box-lullaby"), bench.stored())
        }

    /** Kotlin only: a damaged file would fail every later save too, were it not replaced. */
    @Test
    fun `given a damaged file, when reading, then the defaults, and a choice after it is kept`() =
        runTest {
            bench.damage()

            assertTrue(makeRepository().showsDates())
            assertNull(makeRepository().soundtrackID())
            makeRepository().setShowsDates(false)
            assertFalse(makeRepository().showsDates())
        }

    /** Kotlin only: a typed get would throw on a value of another type. */
    @Test
    fun `given values of another type, when reading, then each is its default`() =
        runTest {
            bench.seed {
                it[stringPreferencesKey("sagaFilm.showsDates")] = "no"
                it[booleanPreferencesKey("sagaFilm.soundtrackID")] = true
            }

            assertTrue(makeRepository().showsDates())
            assertNull(makeRepository().soundtrackID())
        }
}
