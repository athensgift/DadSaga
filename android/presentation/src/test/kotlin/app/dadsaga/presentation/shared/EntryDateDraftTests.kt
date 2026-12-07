package app.dadsaga.presentation.shared

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** A first's date from its photos, until the dad sets it himself (ADR-0101), iOS's `EntryDateDraftTests`. */
class EntryDateDraftTests {
    private val opened = Instant.ofEpochSecond(10_000_000)
    private val earliest = Instant.ofEpochSecond(1_000_000)
    private val taken = Instant.ofEpochSecond(5_000_000)

    private fun draft(photosMayDate: Boolean = true) = EntryDateDraft(opened, earliest..opened, photosMayDate)

    private fun photos(vararg dates: Instant?): PhotoDrafts =
        PhotoDrafts().append(dates.mapIndexed { index, date -> PickedPhoto(byteArrayOf(index.toByte()), date) })

    private fun PhotoDrafts.keyOf(date: Instant): String = items.first { it.takenAt == date }.key

    @Test
    fun `given a photo that says when it was taken, when it is picked, then the date is that time, from the photo`() {
        val photos = photos(taken)
        assertEquals(taken, draft().date(photos))
        assertTrue(draft().isFromPhoto(photos))
    }

    @Test
    fun `given a photo that says no time, when it is picked, then the date stays as it opened`() {
        val photos = photos(null)
        assertEquals(opened, draft().date(photos))
        assertFalse(draft().isFromPhoto(photos))
    }

    @Test
    fun `given a date the dad set, when a dated photo is picked before or after it, then his date stays`() {
        val his = LocalDate.of(1970, 3, 30)
        assertEquals(taken, draft().date(photos(taken)))

        val set = draft().withHandSet(his, ZoneOffset.UTC)

        val expected = his.atTime(opened.atZone(ZoneOffset.UTC).toLocalTime()).toInstant(ZoneOffset.UTC)
        assertEquals(expected, set.date(photos(taken)))
        assertEquals(expected, set.date(photos(taken, earliest)))
        assertFalse(set.isFromPhoto(photos(taken)))
        assertFalse(set.mayReadPhotos)
    }

    @Test
    fun `given a photo before the earliest day, when it is picked, then the date stays, never clamped`() {
        val photos = photos(earliest.minusSeconds(1))
        assertEquals(opened, draft().date(photos))
        assertFalse(draft().isFromPhoto(photos))
    }

    @Test
    fun `given photos taken on the range's first and last instants, when picked, then each may date it`() {
        assertEquals(earliest, draft().date(photos(earliest)))
        assertEquals(opened, draft().date(photos(opened)))
        assertTrue(draft().isFromPhoto(photos(opened)))
    }

    @Test
    fun `given a photo after now, when it is picked, then the date stays`() {
        assertEquals(opened, draft().date(photos(opened.plusSeconds(60))))
    }

    @Test
    fun `given several photos, when one is out of range, then the earliest in range wins, whichever is the cover`() {
        val later = taken.plusSeconds(3_600)
        var photos = photos(later, earliest.minusSeconds(86_400), taken, null)
        assertEquals(taken, draft().date(photos))

        photos = photos.makeCover(photos.items.last().key)
        assertEquals(taken, draft().date(photos))

        photos = photos.remove(photos.keyOf(taken))
        assertEquals(later, draft().date(photos))

        photos = photos.remove(photos.keyOf(later))
        assertEquals(opened, draft().date(photos))
    }

    @Test
    fun `given a page whose photos may not date it, when a dated photo is picked, then the date stays`() {
        assertEquals(opened, draft(photosMayDate = false).date(photos(taken)))
        assertFalse(draft(photosMayDate = false).isFromPhoto(photos(taken)))
        assertFalse(draft(photosMayDate = false).mayReadPhotos)
        assertTrue(draft().mayReadPhotos)
    }

    @Test
    fun `given a stored photo, when the page opens, then it says no time`() {
        assertEquals(opened, draft().date(PhotoDrafts.of(listOf("a"))))
    }

    @Test
    fun `given a day chosen by hand, when it becomes the date, then it keeps the opened time of day`() {
        val zone = ZoneId.of("Europe/Athens")
        val openedHere =
            LocalDate
                .of(2026, 6, 10)
                .atTime(LocalTime.of(18, 30))
                .atZone(zone)
                .toInstant()
        val sut = EntryDateDraft(openedHere, Instant.EPOCH..openedHere, photosMayDate = true)

        val set = sut.withHandSet(LocalDate.of(2026, 6, 2), zone)

        assertEquals(
            LocalDate.of(2026, 6, 2).atTime(LocalTime.of(18, 30)),
            set.date(PhotoDrafts()).atZone(zone).toLocalDateTime(),
        )
    }

    @Test
    fun `given today chosen on a page opened earlier today, when it becomes the date, then it is not after now`() {
        val zone = ZoneOffset.UTC
        val now = LocalDate.of(2026, 6, 10).atTime(9, 0).toInstant(zone)
        // A recorded first opened with its own date, later in a day than now's time.
        val ownDate = LocalDate.of(2026, 6, 1).atTime(22, 0).toInstant(zone)
        val sut = EntryDateDraft(ownDate, Instant.EPOCH..now, photosMayDate = false)

        assertEquals(now, sut.withHandSet(LocalDate.of(2026, 6, 10), zone).date(PhotoDrafts()))
    }

    @Test
    fun `given a day whose opened time a clock change skips, when chosen, then the time moves forward`() {
        val zone = ZoneId.of("Europe/Athens")
        // 03:30 doesn't exist in Athens on 29 March 2026: the clocks go from 03:00 to 04:00.
        val openedHere =
            LocalDate
                .of(2026, 6, 10)
                .atTime(LocalTime.of(3, 30))
                .atZone(zone)
                .toInstant()
        val sut = EntryDateDraft(openedHere, Instant.EPOCH..openedHere, photosMayDate = true)

        val set = sut.withHandSet(LocalDate.of(2026, 3, 29), zone)

        assertEquals(
            LocalDate.of(2026, 3, 29).atTime(LocalTime.of(4, 30)),
            set.date(PhotoDrafts()).atZone(zone).toLocalDateTime(),
        )
    }

    @Test
    fun `given a day set by hand or a photo dating it, when asked, then it has moved, and with neither it hasn't`() {
        assertFalse(draft().hasMoved(PhotoDrafts()))
        assertFalse(draft().hasMoved(photos(null)))
        assertTrue(draft().hasMoved(photos(taken)))
        assertFalse(draft(photosMayDate = false).hasMoved(photos(taken)))
        assertTrue(draft().withHandSet(LocalDate.of(1970, 3, 30), ZoneOffset.UTC).hasMoved(PhotoDrafts()))
    }
}
