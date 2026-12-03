package app.dadsaga.presentation.home

import app.dadsaga.domain.ProgressEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds

/**
 * A skill's mark waits under its celebration, then rises (ADR-0059 §2, ADR-0100 §5), the marks' cases of iOS's
 * "HomeViewModel, level and skills".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeSkillRiseTests {
    private val celebration = HomeViewModel.CELEBRATION_TIME

    @Test
    fun `given a quest just recorded, when its celebration shows, then its mark waits, then rises once it goes`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut)
            assertTrue(sut.growths.all { it == 0.0 })
            assertEquals(listOf(0, 0, 0, 0), sut.rises)
            // Not even if home is read again meanwhile.
            sut.onForeground()
            runCurrent()
            assertTrue(sut.growths.all { it == 0.0 })

            pass(celebration)

            assertTrue(sut.growths[0] > 0.0)
            assertEquals(listOf(1, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given a quest just recorded, when undone under its celebration, then its mark never moved, nothing rises`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)

            sut.undoLastRecord()
            runCurrent()
            pass(celebration)

            assertTrue(sut.growths.all { it == 0.0 })
            assertEquals(listOf(0, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given a quest whose mark has risen, when it is undone, then the mark is lower at once, with no new rise`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            record(sut)
            pass(celebration)

            sut.undoLastRecord()
            runCurrent()

            assertTrue(sut.growths.all { it == 0.0 })
            assertEquals(listOf(1, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given a quest under its celebration, when undoing it fails, then its mark shows what it grew, with no rise`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), recording = recording)
            record(sut)
            recording.undoFails = true

            sut.undoLastRecord()
            runCurrent()

            assertTrue(sut.growths[0] > 0.0)
            assertEquals(listOf(0, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given a mark waiting, when its entries are deleted meanwhile, then it is lower at once`() =
        runTest {
            val stores =
                HomeStores(HomeStub.profile, events = listOf(HomeStub.entry(ProgressEvent.Kind.Quest("q1"))))
            val sut = home(stores.overview(), recording = ControlledRecording(stores))
            val before = sut.growths[0]
            assertTrue(before > 0.0)
            record(sut)
            assertEquals(before, sut.growths[0])

            // As from the timeline: both care entries go.
            stores.progress.fetchEvents().forEach { stores.progress.delete(it.id) }
            sut.onForeground()
            runCurrent()

            assertEquals(0.0, sut.growths[0])
            assertEquals(listOf(0, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given two quick cards, when each celebration goes, then the mark rises one card at a time`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut)
            pass(500.milliseconds)
            record(sut)
            // The first's celebration was replaced: its mark rose to one card.
            val oneCard = sut.growths[0]
            assertTrue(oneCard > 0.0)
            assertEquals(listOf(1, 0, 0, 0), sut.rises)

            pass(celebration)
            assertTrue(sut.growths[0] > oneCard)
            assertEquals(listOf(2, 0, 0, 0), sut.rises)
        }

    @Test
    fun `given a boss, when its celebration goes, then its skill's mark rises too`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores))

            record(sut, "b1")
            assertEquals(0.0, sut.growths[0])
            pass(celebration)

            assertTrue(sut.growths[0] > 0.0)
            assertEquals(listOf(1, 0, 0, 0), sut.rises)
        }
}
