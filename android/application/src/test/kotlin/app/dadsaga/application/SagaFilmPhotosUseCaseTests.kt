package app.dadsaga.application

import app.dadsaga.domain.PhotoFace
import app.dadsaga.domain.PhotoFraming
import app.dadsaga.domain.PhotoRating
import app.dadsaga.domain.PhotoRegion
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.domain.SagaScene
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The Swift core's `SagaFilmPhotosUseCaseTests`: choosing a film's further photos and finding what its camera looks at
 * (ADR-0047). Kotlin only: what a cancel returns.
 */
class SagaFilmPhotosUseCaseTests {
    private val fixture = SagaFilmFixture()
    private val ratings = mapOf("a" to -0.5, "b" to 0.9, "c" to 0.1, "d" to 0.4)

    /** A first with a cover and [further] photos, in the film of everything. */
    private suspend fun filmWith(vararg further: String): SagaFilm {
        fixture.family()
        fixture.progress.add(
            event(ProgressEvent.Kind.First("f-walk"), fixture.anna.id, fixture.date(3))
                .copy(photoIDs = listOf("cover") + further),
        )
        return checkNotNull(fixture.sut().execute(null, SagaPeriod.Everything, fixture.date(4)))
    }

    private suspend fun firstWithFivePhotos() = filmWith("a", "b", "c", "d")

    private fun photoIDs(film: SagaFilm) = film.storyboard.scenes.mapNotNull { (it.kind as? SagaScene.Kind.Photo)?.id }

    @Test
    fun `Given a first with four further photos, when choosing, then the three best play and only they are read`() =
        runTest {
            val original = firstWithFivePhotos()
            val store = NamedPhotoStore()

            val chosen = DefaultChooseSagaFilmPhotosUseCase(store, FakePhotoAnalyzer(ratings)).execute(original)

            assertEquals(listOf("a", "b", "c"), photoIDs(original))
            assertEquals(listOf("b", "c", "d"), photoIDs(chosen))
            assertEquals(original.storyboard.seconds, chosen.storyboard.seconds)
            // The film keeps the dad's title for its credits (ADR-0055 §9).
            assertEquals("t1", original.title?.id)
            assertEquals(original.title, chosen.title)
            assertEquals(listOf("a", "b", "c", "d"), store.read.sorted())
        }

    @Test
    fun `Given photos the device can't rate, when choosing, then the film is the one the sheet showed`() =
        runTest {
            val original = firstWithFivePhotos()

            val chosen = DefaultChooseSagaFilmPhotosUseCase(NamedPhotoStore(), FakePhotoAnalyzer()).execute(original)

            assertEquals(original.storyboard, chosen.storyboard)
        }

    @Test
    fun `Given every further photo fits, when choosing, then no photo is read`() =
        runTest {
            val original = filmWith("a")
            val store = NamedPhotoStore()

            val chosen =
                DefaultChooseSagaFilmPhotosUseCase(store, FakePhotoAnalyzer(mapOf("a" to 1.0))).execute(original)

            assertEquals(original.storyboard, chosen.storyboard)
            assertTrue(store.read.isEmpty())
        }

    @Test
    fun `Given a further photo whose file is damaged, when choosing, then it is neither rated nor in the film`() =
        runTest {
            val original = firstWithFivePhotos()
            val store = NamedPhotoStore(unreadable = setOf("a"))

            val chosen =
                DefaultChooseSagaFilmPhotosUseCase(store, FakePhotoAnalyzer(ratings + ("a" to 1.0))).execute(original)

            assertEquals(listOf("b", "c", "d"), photoIDs(chosen))
            assertTrue(store.read.isEmpty())
        }

    @Test
    fun `Given a store that can't say which photos can be read, when choosing, then they are chosen as if all could`() =
        runTest {
            val original = firstWithFivePhotos()
            val store = NamedPhotoStore(failsToCheck = true)

            val chosen = DefaultChooseSagaFilmPhotosUseCase(store, FakePhotoAnalyzer(ratings)).execute(original)

            assertEquals(listOf("b", "c", "d"), photoIDs(chosen))
        }

    /** A cancel that reaches a photo being read, checked or rated: each throws, none gives a half-chosen film. */
    @Test
    fun `Given a cancel while the photos are checked, read or rated, when choosing, then the film is as given`() =
        runTest {
            val original = firstWithFivePhotos()
            val checking =
                object : PhotoStore by NamedPhotoStore() {
                    override suspend fun readablePhotos(among: Set<String>): Set<String> = awaitCancellation()
                }
            val reading =
                object : PhotoStore by NamedPhotoStore() {
                    override suspend fun thumbnail(
                        id: String,
                        maxPixelSize: Int,
                    ): ByteArray = awaitCancellation()
                }
            val rating =
                object : PhotoAnalyzer by FakePhotoAnalyzer() {
                    override suspend fun rating(imageData: ByteArray): PhotoRating = awaitCancellation()
                }
            val cases =
                listOf(
                    DefaultChooseSagaFilmPhotosUseCase(checking, FakePhotoAnalyzer(ratings)),
                    DefaultChooseSagaFilmPhotosUseCase(reading, FakePhotoAnalyzer(ratings)),
                    DefaultChooseSagaFilmPhotosUseCase(NamedPhotoStore(), rating),
                )

            for (sut in cases) {
                var chosen: SagaFilm? = null
                val job = launch { chosen = sut.execute(original) }
                runCurrent()
                assertNull(chosen)
                job.cancelAndJoin()

                assertSame(original, chosen)
            }
        }

    /** An analyzer that never suspends doesn't see the cancel: the use case does, before the next photo. */
    @Test
    fun `Given a cancel seen by nothing it calls, when choosing, then no other photo is read, the film is as given`() =
        runTest {
            val original = firstWithFivePhotos()
            val store = NamedPhotoStore()
            val cancelling =
                object : PhotoAnalyzer by FakePhotoAnalyzer() {
                    override suspend fun rating(imageData: ByteArray): PhotoRating {
                        currentCoroutineContext().job.cancel()
                        return PhotoRating(score = 1.0, isUtility = false)
                    }
                }
            var chosen: SagaFilm? = null

            launch { chosen = DefaultChooseSagaFilmPhotosUseCase(store, cancelling).execute(original) }.join()

            assertSame(original, chosen)
            assertEquals(listOf("a"), store.read)
        }

    @Test
    fun `Given a child and an adult, when finding the subject, then it is around the child`() =
        runTest {
            val child = PhotoRegion.of(left = 0.1, top = 0.4, width = 0.2, height = 0.2)
            val adult = PhotoRegion.of(left = 0.6, top = 0.1, width = 0.25, height = 0.25)
            val analyzer =
                FakePhotoAnalyzer(faces = listOf(PhotoFace(adult, isChild = false), PhotoFace(child, isChild = true)))

            val framing = checkNotNull(DefaultFindPhotoSubjectUseCase(analyzer).execute(bytes()))

            val subject = framing.region
            assertTrue(framing.showsChild)
            assertTrue(subject.left < child.left && subject.right > child.right && subject.right < adult.left)
        }

    @Test
    fun `Given no face, when finding the subject, then it is what draws the eye, and with nothing none`() =
        runTest {
            val ball = PhotoRegion.of(left = 0.2, top = 0.5, width = 0.1, height = 0.1)

            assertEquals(
                PhotoFraming(ball, showsChild = false),
                DefaultFindPhotoSubjectUseCase(FakePhotoAnalyzer(salient = listOf(ball))).execute(bytes()),
            )
            assertNull(DefaultFindPhotoSubjectUseCase(FakePhotoAnalyzer()).execute(bytes()))
        }
}
