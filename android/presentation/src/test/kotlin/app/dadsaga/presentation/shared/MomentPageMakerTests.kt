package app.dadsaga.presentation.shared

import app.dadsaga.application.testDad
import app.dadsaga.domain.CapturedMoment
import app.dadsaga.domain.DateInterval
import app.dadsaga.presentation.home.HomeStub
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.ZoneOffset
import java.util.UUID

/** A first's page, new or recorded (ADR-0104 §2, ADR-0105 §4), iOS's `MomentsFormatter.newPage` and `details`. */
class MomentPageMakerTests {
    private val zone = ZoneOffset.UTC
    private val now = HomeStub.today
    private val niko = HomeStub.niko
    private val steps = HomeStub.catalog.firsts.first { it.id == "f1" }

    @Test
    fun `given a new first, when its page opens, then it is dated now from the birth day, photos free to date it`() {
        val details = MomentPageMaker.newPage(steps, niko, now, zone)

        val birth = checkNotNull(niko.birthDay).start(zone)
        assertEquals(EntryDateDraft(now, birth..now, photosMayDate = true), details.date)
        assertEquals(MomentEntry.New("f1"), details.page.entry)
        assertEquals(birth.atZone(zone).toLocalDate(), details.page.earliestDay)
        assertEquals(now.atZone(zone).toLocalDate(), details.page.latestDay)
        assertEquals("", details.page.openedNote)
        assertEquals(MomentPageMaker.title(steps), details.page.title)
    }

    @Test
    fun `given a first before birth, when its page opens, then its range has no lower bound`() {
        val details = MomentPageMaker.newPage(HomeStub.picture, niko, now, zone)

        assertEquals(DateInterval.DISTANT_PAST, details.date.range.start)
        assertNull(details.page.earliestDay)
    }

    @Test
    fun `given a recorded first dated before its earliest day, when its page opens, then its range keeps its day`() {
        val early = checkNotNull(niko.birthDay).start(zone) - Duration.ofDays(3)
        val moment = CapturedMoment(UUID.randomUUID(), testDad, steps, early, "νωρίς", emptyList())

        val details = MomentPageMaker.recorded(moment, niko, now, zone)

        assertEquals(early..now, details.date.range)
        assertEquals(early, details.date.opened)
        assertTrue(details.date.photosMayDate)
        assertEquals("νωρίς", details.page.openedNote)
        assertEquals(
            MomentEntry.Recorded(moment.eventID, EntryDeletionPrompt.of(hasPhotos = false, hasNote = true)),
            details.page.entry,
        )
    }

    @Test
    fun `given a recorded first with photos, when its page opens, then its photos may not date it`() {
        val moment = CapturedMoment(UUID.randomUUID(), testDad, steps, now, null, listOf("a", "b"))

        val details = MomentPageMaker.recorded(moment, niko, now, zone)

        assertFalse(details.date.photosMayDate)
        assertEquals(listOf("a", "b"), details.page.photoIDs)
    }
}
