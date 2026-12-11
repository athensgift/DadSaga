package app.dadsaga.data

import app.dadsaga.application.Soundtrack
import app.dadsaga.application.SoundtrackLicence
import app.dadsaga.domain.LocalizedText
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.InputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.isRegularFile

/**
 * The film's real catalog, read from the Swift core's music folder as the app's assets hold it (ADR-0121 §4). The name
 * and the cases are the Swift suite's; that every track outlasts the longest film is
 * [EveryTrackOutlastsTheLongestFilmTests].
 */
class BundledSoundtrackRepositoryTests {
    @Test
    fun `given the bundled music, when fetching, then the five original tracks are titled in el and en, and bundled`() =
        runTest {
            val soundtracks = SagaMusicFolder.repository().fetchSoundtracks()

            assertEquals(
                listOf("saga-theme", "candles-and-confetti", "music-box-lullaby", "great-adventure", "like-yesterday"),
                soundtracks.map { it.id },
            )
            for (track in soundtracks) {
                assertEquals(SoundtrackLicence.ORIGINAL, track.licence, track.id)
                assertEquals("DadSaga", track.artist, track.id)
                val texts = listOf(track.title.el, track.title.en, track.mood.el, track.mood.en)
                assertTrue(texts.none { it.isEmpty() }, track.id)
                assertTrue(SagaMusicFolder.file(track.audio).isRegularFile(), "${track.id}: ${track.audio}")
            }
        }

    @Test
    fun `given the bundled Greek titles, when fetching, then they are read as UTF-8`() =
        runTest {
            val theme = SagaMusicFolder.repository().fetchSoundtracks().first()

            assertEquals(LocalizedText(el = "Το θέμα της ιστορίας", en = "Saga Theme"), theme.title)
        }

    @Test
    fun `given a track with a licence other than original or CC0, when mapping, then UnknownLicence is thrown`() {
        val error = assertThrows<ContentDataError> { dto(licence = "CC-BY").toDomain() }

        assertEquals(ContentDataError.UnknownLicence(itemID = "t", licence = "CC-BY"), error)
        // The Swift core's raw values, as written: another case is another licence.
        assertThrows<ContentDataError.UnknownLicence> { dto(licence = "CC0").toDomain() }
    }

    @Test
    fun `given a CC0 track, when mapping, then it keeps its bilingual title and mood, credit, licence and file`() {
        val track =
            SoundtrackDto(
                id = "t",
                file = "t.m4a",
                title = LocalizedTextDto(el = "Tune", en = "Tune"),
                mood = LocalizedTextDto(el = "Ήρεμο", en = "Calm"),
                artist = "Someone",
                licence = "cc0",
                source = "https://example.com",
            ).toDomain()

        assertEquals(
            Soundtrack(
                id = "t",
                title = LocalizedText(el = "Tune", en = "Tune"),
                mood = LocalizedText(el = "Ήρεμο", en = "Calm"),
                artist = "Someone",
                licence = SoundtrackLicence.CC0,
                audio = "t.m4a",
            ),
            track,
        )
    }

    @Test
    fun `given two tracks with the same id, when validating, then DuplicateID is thrown`() {
        val track = track(id = "dup")

        val error = assertThrows<ContentDataError> { ContentValidator.validate(listOf(track, track)) }

        assertEquals(ContentDataError.DuplicateID("dup"), error)
    }

    @Test
    fun `given a title, a mood or an artist that is blank, when validating, then EmptyText is thrown`() {
        val blank =
            listOf(
                track(title = LocalizedText(el = "", en = "T")),
                track(mood = LocalizedText(el = "Μ", en = " ")),
                track(artist = " \n"),
            )

        for (track in blank) {
            val error = assertThrows<ContentDataError> { ContentValidator.validate(listOf(track)) }

            assertEquals(ContentDataError.EmptyText(itemID = "t"), error, track.toString())
        }
        ContentValidator.validate(listOf(track()))
    }

    @Test
    fun `given a folder without the catalog, when fetching, then MissingResource is thrown`() =
        runTest {
            val error = runCatching { repository { null }.fetchSoundtracks() }.exceptionOrNull()

            assertEquals(ContentDataError.MissingResource("soundtracks"), error)
        }

    @Test
    fun `given a track whose file isn't in the folder, when fetching, then MissingResource names the file`() =
        runTest {
            val catalog =
                """[{"id":"t","file":"nope.m4a","title":{"el":"Τ","en":"T"},"mood":{"el":"Μ","en":"M"},""" +
                    """"artist":"A","licence":"cc0","source":"s"}]"""
            val repository = repository { catalog.byteInputStream() }

            val error = runCatching { repository.fetchSoundtracks() }.exceptionOrNull()

            assertEquals(ContentDataError.MissingResource("nope.m4a"), error)
            // The same catalog with its file there is read: the file alone refused it.
            val withItsFile = BundledSoundtrackRepository({ catalog.byteInputStream() }, { true })
            assertEquals(1, withItsFile.fetchSoundtracks().size)
        }

    @Test
    fun `given a catalog that isn't JSON, or lacks a key, when fetching, then Undecodable is thrown`() =
        runTest {
            val withoutMood =
                """[{"id":"t","file":"t.m4a","title":{"el":"Τ","en":"T"},"artist":"A","licence":"cc0","source":"s"}]"""

            for (text in listOf("[{", "{}", withoutMood)) {
                val repository = repository { text.byteInputStream() }

                val error = runCatching { repository.fetchSoundtracks() }.exceptionOrNull()

                assertEquals(ContentDataError.Undecodable("soundtracks"), error, text)
            }
        }

    @Test
    fun `given two calls, one after the other and at the same time, when fetching, then the catalog is read once`() =
        runTest {
            val reads = AtomicInteger(0)
            val repository = repository { SagaMusicFolder.open(it).also { reads.incrementAndGet() } }

            val together = List(2) { async { repository.fetchSoundtracks() } }.awaitAll()
            val after = repository.fetchSoundtracks()

            assertEquals(1, reads.get())
            together.forEach { assertSame(after, it) }
        }

    @Test
    fun `given a read that throws, when fetching again, then it reads again`() =
        runTest {
            val results = ArrayDeque<(String) -> InputStream?>(listOf({ null }, SagaMusicFolder::open))
            val repository = repository { results.removeFirst()(it) }

            val first = runCatching { repository.fetchSoundtracks() }.exceptionOrNull()

            assertTrue(first is ContentDataError.MissingResource)
            assertEquals(5, repository.fetchSoundtracks().size)
        }

    /** A repository over a catalog of the test's own, in the real music folder. */
    private fun repository(open: (String) -> InputStream?) = BundledSoundtrackRepository(open, SagaMusicFolder::has)

    private fun dto(licence: String) =
        SoundtrackDto(
            id = "t",
            file = "t.m4a",
            title = LocalizedTextDto(el = "T", en = "T"),
            mood = LocalizedTextDto(el = "M", en = "M"),
            artist = "A",
            licence = licence,
            source = "https://example.com",
        )

    private fun track(
        id: String = "t",
        title: LocalizedText = LocalizedText(el = "Τ", en = "T"),
        mood: LocalizedText = LocalizedText(el = "Μ", en = "M"),
        artist: String = "A",
    ) = Soundtrack(id, title, mood, artist, licence = SoundtrackLicence.CC0, audio = "t.m4a")
}
