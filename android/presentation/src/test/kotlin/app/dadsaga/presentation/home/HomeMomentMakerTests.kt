package app.dadsaga.presentation.home

import app.dadsaga.application.HomeOverview
import app.dadsaga.application.testDad
import app.dadsaga.domain.CapturedMoment
import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.shared.EntryDateDraft
import app.dadsaga.presentation.shared.MomentDeletionPrompt
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.ZoneOffset
import java.util.UUID

/** The grid and a first's page (ADR-0104 §1, §2), iOS's `MomentsFormatter` capture, `newPage` and `details`. */
class HomeMomentMakerTests {
    private val catalog =
        HomeStub.catalogWith(firsts = HomeStub.catalog.firsts + listOf(HomeStub.picture, HomeStub.retired))
    private val zone = ZoneOffset.UTC
    private val now = HomeStub.today
    private val niko = HomeStub.niko
    private val steps = HomeStub.catalog.firsts.first { it.id == "f1" }

    private suspend fun overview(
        profile: PlayerProfile = HomeStub.profile,
        events: List<ProgressEvent> = emptyList(),
    ): HomeOverview = checkNotNull(HomeStores(profile, catalog, events).overview().execute(null, null, now))

    private fun choice(capture: MomentCapture): List<String> = (capture.step as MomentStep.Choice).firsts.map { it.id }

    @Test
    fun `given a captured first and a retired one, when the grid opens, then neither is offered`() =
        runTest {
            val overview = overview(events = listOf(HomeStub.entry(ProgressEvent.Kind.First("f1"))))

            val capture = HomeMomentMaker.capture(overview)

            assertEquals(listOf("f2", HomeStub.picture.id), choice(capture))
            assertEquals(niko.id, capture.childID)
            assertEquals(LocalizedText.Verbatim(niko.name), capture.title)
        }

    @Test
    fun `given a child not born yet, when the grid opens, then only firsts before birth are offered`() =
        runTest {
            val coming = Child(name = "Μικρό", birthDay = null)
            val overview = overview(PlayerProfile(id = testDad, children = listOf(coming), heroClassID = "h-cool"))

            assertEquals(listOf(HomeStub.picture.id), choice(HomeMomentMaker.capture(overview)))
        }

    @Test
    fun `given a new first, when its page opens, then it is dated now from the birth day, photos free to date it`() {
        val details = HomeMomentMaker.newPage(steps, niko, now, zone)

        val birth = checkNotNull(niko.birthDay).start(zone)
        assertEquals(EntryDateDraft(now, birth..now, photosMayDate = true), details.date)
        assertEquals(MomentEntry.New("f1"), details.page.entry)
        assertEquals(birth.atZone(zone).toLocalDate(), details.page.earliestDay)
        assertEquals(now.atZone(zone).toLocalDate(), details.page.latestDay)
        assertEquals("", details.page.openedNote)
        assertEquals(HomeMomentMaker.title(steps), details.page.title)
    }

    @Test
    fun `given a first before birth, when its page opens, then its range has no lower bound`() {
        val details = HomeMomentMaker.newPage(HomeStub.picture, niko, now, zone)

        assertEquals(EntryDateDraft.DISTANT_PAST, details.date.range.start)
        assertNull(details.page.earliestDay)
    }

    @Test
    fun `given a recorded first dated before its earliest day, when its page opens, then its range keeps its day`() {
        val early = checkNotNull(niko.birthDay).start(zone) - Duration.ofDays(3)
        val moment = CapturedMoment(UUID.randomUUID(), testDad, steps, early, "νωρίς", emptyList())

        val details = HomeMomentMaker.details(moment, niko, now, zone)

        assertEquals(early..now, details.date.range)
        assertEquals(early, details.date.opened)
        assertTrue(details.date.photosMayDate)
        assertEquals("νωρίς", details.page.openedNote)
        assertEquals(
            MomentEntry.Recorded(moment.eventID, MomentDeletionPrompt.of(hasPhotos = false, hasNote = true)),
            details.page.entry,
        )
    }

    @Test
    fun `given a recorded first with photos, when its page opens, then its photos may not date it`() {
        val moment = CapturedMoment(UUID.randomUUID(), testDad, steps, now, null, listOf("a", "b"))

        val details = HomeMomentMaker.details(moment, niko, now, zone)

        assertFalse(details.date.photosMayDate)
        assertEquals(listOf("a", "b"), details.page.photoIDs)
    }

    @Test
    fun `given a moment of the child shown, when edited, its page is the root, another's isn't found`() =
        runTest {
            val entry = HomeStub.entry(ProgressEvent.Kind.First("f1"))
            val overview = overview(events = listOf(entry))

            val capture = checkNotNull(HomeMomentMaker.edit(overview, entry.id, now, zone))

            assertTrue(capture.step is MomentStep.Details)
            assertNull(HomeMomentMaker.edit(overview, UUID.randomUUID(), now, zone))
        }
}
