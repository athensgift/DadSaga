package app.dadsaga.presentation.home

import app.dadsaga.application.AppLink
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.presentation.root.RootLinks
import app.dadsaga.presentation.shared.HomeChoice
import app.dadsaga.presentation.shared.MomentEntry
import app.dadsaga.presentation.shared.UnsavedScope
import app.dadsaga.presentation.shared.UnsavedWork
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

/**
 * Links from outside the app on home (ADR-0023, ADR-0050 §4, ADR-0113 §5): they wait for whatever the dad hasn't saved,
 * open once, for the right child, and never record. iOS's `DeepLinkTests` and `HomeLinkTests`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeLinkTests {
    private val niko = HomeStub.niko
    private val eleni = HomeStub.eleni
    private val eleniQuest = AppLink.Quest("q1", eleni.id)
    private val pending = MutableStateFlow<AppLink?>(null)
    private val work = UnsavedWork()
    private val choice = HomeChoice()
    private val handled = mutableListOf<AppLink>()
    private val links =
        RootLinks(pending, work) {
            handled += it
            pending.compareAndSet(it, null)
        }

    /** Home with [profile]; any write the test didn't ask for through a recording of its own fails it. */
    private inner class Rig(
        test: TestScope,
        profile: PlayerProfile = HomeStub.family,
        catalog: ContentCatalog = HomeStub.catalog,
        records: Boolean = false,
    ) {
        val stores = HomeStores(profile, catalog)
        val overview = ControlledOverview(stores.overview())
        val recording = ControlledRecording(stores)
        val sut =
            test.home(overview, recording = recording.takeIf { records }, choice = choice, links = links)
    }

    private fun TestScope.arrive(link: AppLink) {
        pending.value = link
        runCurrent()
    }

    private val HomeViewModel.questID: String? get() = (sheet?.card as? QuestDetail)?.id

    // iOS's DeepLinkTests.

    @Test
    fun `given a quest link for the second child, when it arrives, then she shows with the quest open, unrecorded`() =
        runTest {
            val rig = Rig(this)

            // Eleni is past every world, so home lists no quests for her: the link still opens the one it names.
            arrive(eleniQuest)

            assertEquals(eleni.id, choice.selection.childID)
            assertEquals("q1", rig.sut.questID)
            assertEquals(
                eleni.id,
                rig.sut.sheet
                    ?.card
                    ?.childID,
            )
            assertEquals(listOf<AppLink>(eleniQuest), handled)
            assertTrue(
                rig.stores.progress
                    .fetchEvents()
                    .isEmpty(),
            )
        }

    @Test
    fun `given a quest that is gone or too early for the child, when its link arrives, then no sheet opens`() =
        runTest {
            val rig = Rig(this)

            arrive(AppLink.Quest("removed", eleni.id))
            assertNull(rig.sut.sheet)
            assertEquals(eleni.id, choice.selection.childID)

            arrive(AppLink.Quest("q2", niko.id))
            assertNull(rig.sut.sheet)
            assertEquals(niko.id, choice.selection.childID)
        }

    @Test
    fun `given a link with a quest's id from before a rename, when it arrives, then that quest opens`() =
        runTest {
            val (first, others) = HomeStub.catalog.quests.partition { it.id == "q1" }
            val renamed = first.map { it.copy(formerIDs = listOf("q1-before")) } + others
            val rig = Rig(this, catalog = HomeStub.catalogWith(quests = renamed))

            arrive(AppLink.Quest("q1-before", niko.id))

            assertEquals("q1", rig.sut.questID)
        }

    @Test
    fun `given a link for a child no longer in the family, when it arrives, then home shows the first child`() =
        runTest {
            val rig = Rig(this)
            rig.sut.selectChild(eleni.id)
            runCurrent()

            arrive(AppLink.Quest("q1", UUID(0, 9)))

            assertEquals(niko.id, choice.selection.childID)
            assertNull(rig.sut.sheet)
            assertEquals(1, handled.size)
        }

    @Test
    fun `given a first's link, when it arrives, then its page opens, and one that is gone opens only home`() =
        runTest {
            val rig = Rig(this, records = true)
            saveFirst(rig.sut, note = "Τρία βήματα!")
            val id =
                rig.stores.progress
                    .fetchEvents()
                    .single()
                    .id

            arrive(AppLink.Moment(id, niko.id))
            val page = rig.sut.sheet?.momentPage
            assertEquals(id, (page?.page?.entry as? MomentEntry.Recorded)?.momentID)
            assertEquals(
                "Τρία βήματα!",
                rig.sut.sheet
                    ?.journal
                    ?.note,
            )

            arrive(AppLink.Moment(UUID(0, 9), niko.id))
            assertNull(rig.sut.sheet)
        }

    @Test
    fun `given an open sheet and another world shown, when a child's link arrives, then both give way to the child`() =
        runTest {
            val rig = Rig(this)
            choice.showWorld("w2", checkNotNull(rig.stores.overview().execute(null, null, HomeStub.today)))
            rig.sut.onForeground()
            runCurrent()
            rig.sut.startCapture()

            arrive(AppLink.Child(niko.id))

            assertNull(rig.sut.sheet)
            assertEquals(HomeChoice.Selection(niko.id, null), choice.selection)
        }

    // iOS's HomeLinkTests.

    @Test
    fun `given a note half written, when a link arrives, then it waits, and opens once the dad discards`() =
        runTest {
            val rig = Rig(this)
            rig.sut.selectCard("q1")
            rig.sut.noteChanged("Καλό")
            runCurrent()
            assertTrue(work.isHeldNow(UnsavedScope.HOME))

            arrive(eleniQuest)
            assertEquals(
                "Καλό",
                rig.sut.sheet
                    ?.journal
                    ?.note,
            )
            assertEquals(niko.id, choice.selection.childID)
            assertTrue(handled.isEmpty())

            rig.sut.dismissSheet()
            rig.sut.discardChanges()
            runCurrent()
            assertEquals(eleni.id, choice.selection.childID)
            assertEquals(
                eleni.id,
                rig.sut.sheet
                    ?.card
                    ?.childID,
            )
            assertEquals(
                "",
                rig.sut.sheet
                    ?.journal
                    ?.note,
            )
            assertEquals(listOf<AppLink>(eleniQuest), handled)
        }

    @Test
    fun `given a quest saving, when a link arrives, then it opens after the save, and the save stays recorded`() =
        runTest {
            val rig = Rig(this, records = true)
            rig.recording.holds = true
            rig.sut.selectCard("q1")
            rig.sut.completeSelectedQuest()
            runCurrent()

            arrive(eleniQuest)
            assertEquals(niko.id, choice.selection.childID)

            rig.recording.release()
            runCurrent()
            assertEquals(
                1,
                rig.stores.progress
                    .fetchEvents()
                    .size,
            )
            assertEquals(
                eleni.id,
                rig.sut.sheet
                    ?.card
                    ?.childID,
            )
            assertFalse(work.isHeldNow)
        }

    @Test
    fun `given an Undo under way with no sheet, when a link arrives, then it waits for it`() =
        runTest {
            val rig = Rig(this, records = true)
            record(rig.sut)
            rig.recording.undoHolds = true
            rig.sut.undoLastRecord()
            runCurrent()

            arrive(eleniQuest)
            assertNull(rig.sut.sheet)

            rig.recording.release()
            runCurrent()
            assertTrue(
                rig.stores.progress
                    .fetchEvents()
                    .isEmpty(),
            )
            assertEquals("q1", rig.sut.questID)
        }

    @Test
    fun `given a link to one child's quest, when the dad picks another while it loads, then its quest stays shut`() =
        runTest {
            val rig = Rig(this)
            rig.overview.holds = true
            arrive(eleniQuest)

            rig.sut.selectChild(niko.id)
            runCurrent()
            rig.overview.release()
            runCurrent()

            assertEquals(niko.id, choice.selection.childID)
            assertNull(rig.sut.sheet)
        }

    @Test
    fun `given a link loading, when the dad opens a card meanwhile, then his sheet stays`() =
        runTest {
            val rig = Rig(this)
            rig.overview.holds = true
            arrive(eleniQuest)

            rig.sut.selectCard("b1")
            rig.overview.release()
            runCurrent()

            assertEquals(
                "b1",
                rig.sut.sheet
                    ?.card
                    ?.id,
            )
        }

    @Test
    fun `given a link waiting, when a newer one replaces it, then only the newer opens and is handled`() =
        runTest {
            val rig = Rig(this)
            work.set(UnsavedScope.TIMELINE, true)
            arrive(AppLink.Child(niko.id))
            arrive(eleniQuest)

            work.set(UnsavedScope.TIMELINE, false)
            runCurrent()

            assertEquals(eleni.id, choice.selection.childID)
            assertEquals("q1", rig.sut.questID)
            assertEquals(listOf<AppLink>(eleniQuest), handled)
        }

    @Test
    fun `given a link opening, when a newer one arrives during the read, then the older opens no sheet`() =
        runTest {
            val rig = Rig(this)
            rig.overview.holds = true
            arrive(AppLink.Quest("q1", niko.id))
            arrive(AppLink.Child(niko.id))

            rig.overview.release()
            runCurrent()

            assertNull(rig.sut.sheet)
            assertEquals(listOf<AppLink>(AppLink.Child(niko.id)), handled)
        }

    @Test
    fun `given a link waiting, when the dad comes back to the app, then home reads again and the link opens later`() =
        runTest {
            val rig = Rig(this)
            work.set(UnsavedScope.FAMILY, true)
            arrive(eleniQuest)
            val reads = rig.overview.reads

            rig.sut.screenStopped(forRecreation = false)
            rig.sut.screenStarted()
            runCurrent()
            assertEquals(reads + 1, rig.overview.reads)
            assertNull(rig.sut.sheet)

            work.set(UnsavedScope.FAMILY, false)
            runCurrent()
            assertEquals("q1", rig.sut.questID)
        }

    @Test
    fun `given a link from a cold start, when home is made, then it opens on the link's quest`() =
        runTest {
            pending.value = eleniQuest

            val rig = Rig(this)

            assertEquals("q1", rig.sut.questID)
            assertEquals(
                eleni.id,
                rig.sut.sheet
                    ?.card
                    ?.childID,
            )
            assertNull(pending.value)
        }
}
