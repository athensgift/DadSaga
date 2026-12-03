package app.dadsaga.presentation.home

import app.dadsaga.localization.Strings
import app.dadsaga.presentation.onboarding.childScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * "Saved · Undo" (ADR-0021, ADR-0100 §4), iOS's "HomeViewModel, undo offers" and the Undo cases of
 * `HomeViewModelTests` and `HomeWhenThingsGoWrongTests`, with Android's own cases for its timers and its one flag.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeUndoTests {
    @Test
    fun `given a quest recorded, when Undo is tapped, then it is as if it never was, with nothing left to undo`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), recording = recording)

            record(sut)
            val offer = requireNotNull(sut.loadedState.undo)
            assertEquals(sut.loadedState.celebration?.id, offer.id)
            assertFalse(offer.didFail)

            sut.undoLastRecord()
            runCurrent()

            assertEquals(1, recording.undone.size)
            assertTrue(stores.progress.fetchEvents().isEmpty())
            assertNull(sut.loadedState.undo)
            assertNull(sut.loadedState.celebration)
            assertNull(
                sut.loaded.cards
                    .first { it.id == "q1" }
                    .footnote,
            )
            assertFalse(sut.loadedState.isSaving)
        }

    @Test
    fun `given an offer, when its time runs out, then it goes and the celebration's own time is not its`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val sut = home(stores.overview(), recording = ControlledRecording(stores), undoTime = 15.seconds)

            record(sut)
            pass(14_900.milliseconds)
            assertNotNull(sut.loadedState.undo)
            pass(100.milliseconds)

            assertNull(sut.loadedState.undo)
        }

    @Test
    fun `given a save under way, when Undo is tapped, then the offer stays so the tap can be made again`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), recording = recording)
            record(sut)
            recording.holds = true
            sut.selectCard("q1")
            sut.completeSelectedQuest()
            runCurrent()

            sut.undoLastRecord()

            assertNotNull(sut.loadedState.undo)
            assertTrue(recording.undone.isEmpty())
            // Once the save ends, Undo takes back that one entry, the newer one, and only it.
            recording.release()
            runCurrent()
            sut.undoLastRecord()
            runCurrent()
            assertEquals(1, recording.undone.size)
            assertEquals(1, stores.progress.fetchEvents().size)
        }

    @Test
    fun `given an offer, when the dad leaves for another tab, then it is over when he is back`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val shown = MutableStateFlow(true)
            val sut = home(stores.overview(), shown = shown, recording = ControlledRecording(stores))
            record(sut)

            shown.value = false
            runCurrent()
            shown.value = true
            runCurrent()

            assertNull(sut.loadedState.undo)
            // A celebration stays.
            assertNotNull(sut.loadedState.celebration)
        }

    @Test
    fun `given a quest still saving, when the dad leaves before it is saved, then no Undo waits on home`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val shown = MutableStateFlow(true)
            val recording = ControlledRecording(stores).apply { holds = true }
            val sut = home(stores.overview(), shown = shown, recording = recording)
            sut.selectCard("q1")
            sut.completeSelectedQuest()
            runCurrent()

            shown.value = false
            runCurrent()
            recording.release()
            runCurrent()
            shown.value = true
            runCurrent()

            assertNotNull(sut.loadedState.celebration)
            assertNull(sut.loadedState.undo)
        }

    @Test
    fun `given an Undo that fails, when it ends, then the bar says so and offers it again with its full time`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), recording = recording)
            record(sut)
            val id = sut.loadedState.undo!!.id
            pass(5.seconds)
            recording.undoFails = true

            sut.undoLastRecord()
            runCurrent()

            assertEquals(UndoOffer(id, didFail = true), sut.loadedState.undo)
            assertFalse(sut.loadedState.isSaving)
            assertEquals(
                Strings.doneTimes(1),
                sut.loaded.cards
                    .first { it.id == "q1" }
                    .footnote,
            )
            pass(5.seconds)
            assertNotNull(sut.loadedState.undo)

            recording.undoFails = false
            sut.undoLastRecord()
            runCurrent()
            assertNull(sut.loadedState.undo)
            assertNull(
                sut.loaded.cards
                    .first { it.id == "q1" }
                    .footnote,
            )
        }

    @Test
    fun `given an Undo still saving, when the dad leaves and it fails, then no Undo waits on home`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val shown = MutableStateFlow(true)
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), shown = shown, recording = recording)
            record(sut)
            recording.undoHolds = true
            recording.undoFails = true
            sut.undoLastRecord()
            runCurrent()

            shown.value = false
            runCurrent()
            recording.release()
            runCurrent()
            shown.value = true
            runCurrent()

            assertNull(sut.loadedState.undo)
        }

    @Test
    fun `given an Undo saving, when a card opens, then it can't close or record until the Undo ends, then is remade`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), recording = recording)
            record(sut, "b1")
            recording.undoHolds = true
            sut.undoLastRecord()
            runCurrent()
            assertTrue(sut.loadedState.isSaving)

            sut.selectCard("b1")
            val opened = sut.sheet?.card as BossDetail
            assertNotNull(opened.recorded)
            sut.dismissSheet()
            sut.defeatSelectedBoss()
            assertNotNull(sut.sheet)

            recording.release()
            runCurrent()

            assertFalse(sut.loadedState.isSaving)
            assertNull((sut.sheet?.card as BossDetail).recorded)
            assertEquals(1, recording.recordedWith.size)
            sut.dismissSheet()
            assertNull(sut.sheet)
        }

    @Test
    fun `given an Undo saving, when its scope is cancelled, then it isn't shown as a failure`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores)
            val scope = childScope()
            val sut = home(stores.overview(), scope = scope, recording = recording)
            record(sut)
            recording.undoHolds = true
            sut.undoLastRecord()
            runCurrent()

            scope.cancel()
            runCurrent()

            assertNull(sut.loadedState.undo)
        }

    @Test
    fun `given a card closed and its quest undone, when home can't be read then, then the card still comes again`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val overview = ControlledOverview(stores.overview())
            val sut = home(overview, recording = ControlledRecording(stores))
            record(sut)
            sut.closeTitleCard()
            runCurrent()

            overview.fails = true
            sut.undoLastRecord()
            runCurrent()
            overview.fails = false
            record(sut)

            assertEquals("t1", sut.loadedState.titleCard?.titleID)
        }

    @Test
    fun `given a card still open and its quest undone, when home can't be read just then, then the card goes too`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val overview = ControlledOverview(stores.overview())
            val sut = home(overview, recording = ControlledRecording(stores))
            record(sut)
            assertNotNull(sut.loadedState.titleCard)

            overview.fails = true
            sut.undoLastRecord()
            runCurrent()

            assertNull(sut.loadedState.titleCard)
            // Nothing to close for a title he no longer holds; a new card for it comes once a card reaches it again.
            sut.closeTitleCard()
            runCurrent()
            assertNull(stores.standing.kept.seenTitleID)
            overview.fails = false
            record(sut)
            assertEquals("t1", sut.loadedState.titleCard?.titleID)
        }

    @Test
    fun `given a title card just closed, when a read from before its close ends late, then the card stays closed`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val overview = ControlledOverview(stores.overview())
            val recording = ControlledRecording(stores).apply { markSeenFails = true }
            val sut = home(overview, recording = recording)
            record(sut)
            // The read takes the card's title from the store, then waits.
            overview.holdsAfterRead = true
            sut.onForeground()
            runCurrent()

            sut.closeTitleCard()
            runCurrent()
            overview.release()
            runCurrent()

            assertNull(sut.loadedState.titleCard)
        }

    @Test
    fun `given a sheet open for the other child, when Undo ends, then the sheet stays that child's`() =
        runTest {
            val stores = HomeStores(HomeStub.family)
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), recording = recording)
            record(sut)
            sut.selectCard("q1")
            val nikos = sut.sheet!!.card.childID
            recording.undoHolds = true
            sut.undoLastRecord()
            runCurrent()

            sut.selectChild(HomeStub.eleni.id)
            runCurrent()
            recording.release()
            runCurrent()

            assertEquals(nikos, sut.sheet?.card?.childID)
        }

    @Test
    fun `given a sheet opened after a record, when undoing fails, then the sheet stays open with no error`() =
        runTest {
            val stores = HomeStores(HomeStub.profile)
            val recording = ControlledRecording(stores)
            val sut = home(stores.overview(), recording = recording)
            record(sut)
            sut.selectCard("b1")
            recording.undoFails = true

            sut.undoLastRecord()
            runCurrent()

            assertEquals("b1", sut.sheet?.card?.id)
            assertNull(sut.sheet?.error)
            assertEquals(true, sut.loadedState.undo?.didFail)
        }
}
