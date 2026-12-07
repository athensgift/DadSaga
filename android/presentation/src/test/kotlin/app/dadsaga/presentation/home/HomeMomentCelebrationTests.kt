package app.dadsaga.presentation.home

import app.dadsaga.domain.ProgressEvent
import app.dadsaga.presentation.shared.MomentPageMaker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds

/** A first's celebration (ADR-0104 §4), iOS's `HomeMomentCelebrationTests`: at once on Save, 3.2 s, with Undo. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeMomentCelebrationTests {
    private val stores = HomeStores(HomeStub.profile)
    private val recording = ControlledRecording(stores)
    private val steps = HomeStub.catalog.firsts.first { it.id == "f1" }

    @Test
    fun `given a first's page, when saving it, then home celebrates at once for longer, and the bar offers its Undo`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)

            saveFirst(sut)

            assertNull(sut.sheet)
            val celebration = checkNotNull(sut.loadedState.celebration)
            assertEquals(MomentPageMaker.title(steps), celebration.moment)
            assertNull(celebration.skill)
            assertEquals(Celebration.Highlight.MOMENT, celebration.highlight)
            assertEquals(celebration.id, sut.loadedState.undo?.id)

            pass(HomeViewModel.CELEBRATION_TIME)
            assertNotNull(sut.loadedState.celebration, "A first's stays past a quest's 2.2 s")
            pass(HomeViewModel.MOMENT_CELEBRATION_TIME - HomeViewModel.CELEBRATION_TIME + 1.milliseconds)
            assertNull(sut.loadedState.celebration)
            // A first grows no skill, so no mark rises (ADR-0059 §2).
            assertTrue(sut.rises.all { it == 0 })
        }

    @Test
    fun `given a first's page, when closing it unsaved, then nothing celebrates`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.startCapture()
            sut.pickFirst("f1")

            sut.dismissSheet()

            assertNull(sut.loadedState.celebration)
        }

    @Test
    fun `given a first just saved, when undoing it on the bar, then its celebration goes and so does the first`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            saveFirst(sut)

            sut.undoLastRecord()
            runCurrent()

            assertNull(sut.loadedState.celebration)
            assertTrue(stores.progress.fetchEvents().isEmpty())
            assertTrue(
                sut.loaded.moments.cards
                    .isEmpty(),
            )
        }

    @Test
    fun `given an edited first, when saving it, then nothing celebrates`() =
        runTest {
            val moment = HomeStub.entry(ProgressEvent.Kind.First("f1"))
            stores.add(moment)
            val sut = home(stores.overview(), recording = recording)
            sut.editMoment(moment.id)
            sut.noteChanged("!")

            sut.saveMoment()
            runCurrent()

            assertNull(sut.sheet)
            assertNull(sut.loadedState.celebration)
        }
}
