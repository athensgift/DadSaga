package app.dadsaga.presentation.timeline

import app.dadsaga.application.PickedFile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.shared.MomentEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneOffset

/** A first's own page from the timeline, as home's, with its date (ADR-0104 §2), iOS's `+Firsts`. */
@OptIn(ExperimentalCoroutinesApi::class)
class TimelineFirstsTests {
    private val rig = TimelineRig(HomeStub.family)

    @Test
    fun `given a first, when opening it from the timeline, then its page has its date, and a changed date is saved`() =
        runTest {
            val sut = timeline(rig)
            val first = sut.row(TimelineItem.Kind.MOMENT)

            sut.edit(first.id)
            val details = checkNotNull(sut.momentPage).details
            assertEquals(TimelineStub.february, details.date.opened)
            assertEquals("πρώτα", details.page.openedNote)
            assertEquals(listOf("p1"), details.page.photoIDs)
            assertEquals(first.id, (details.page.entry as MomentEntry.Recorded).momentID)
            assertEquals(TimelineStub.now.atZone(ZoneOffset.UTC).toLocalDate(), details.page.latestDay)
            assertEquals(TimelineStub.now, details.date.range.endInclusive)
            // From the start of the child's birth day.
            val birth = HomeStub.eleni.birthDay!!.start(ZoneOffset.UTC)
            assertEquals(birth, details.date.range.start)
            assertEquals(birth.atZone(ZoneOffset.UTC).toLocalDate(), details.page.earliestDay)

            sut.setMomentDay(TimelineStub.january.atZone(ZoneOffset.UTC).toLocalDate())
            sut.saveMoment()
            runCurrent()

            assertNull(sut.editor)
            assertEquals(TimelineStub.now, rig.log.lastMomentNow)
            val oldest = sut.content.sections.last()
            assertEquals(listOf(TimelineItem.Kind.MOMENT, TimelineItem.Kind.QUEST), oldest.items.map { it.kind })
        }

    @Test
    fun `given a first opened from the timeline, when deleting it there, then it leaves the timeline`() =
        runTest {
            val sut = timeline(rig)
            val first = sut.row(TimelineItem.Kind.MOMENT)

            sut.edit(first.id)
            sut.deleteMoment()
            runCurrent()

            assertNull(sut.editor)
            assertEquals(listOf(first.id), rig.log.deleted)
            assertEquals(listOf(TimelineItem.Kind.BOSS, TimelineItem.Kind.QUEST), sut.items.map { it.kind })
        }

    @Test
    fun `given a first's page, when saving or deleting fails, then the page stays open and says so`() =
        runTest {
            val sut = timeline(rig)
            sut.edit(sut.row(TimelineItem.Kind.MOMENT).id)
            rig.log.failFromNowOn()

            sut.saveMoment()
            runCurrent()
            assertNotNull(sut.momentPage)
            assertFalse(sut.loaded.isSaving)
            assertEquals(Strings.saveFailed, sut.editor?.error)

            sut.deleteMoment()
            runCurrent()
            assertNotNull(sut.momentPage)
            assertFalse(sut.loaded.isSaving)
            assertEquals(Strings.deleteFailed, sut.editor?.error)
            assertEquals(3, sut.items.size)
        }

    @Test
    fun `given a first's page, when asking to delete it there, then the question is the timeline's own`() =
        runTest {
            val sut = timeline(rig)
            val first = sut.row(TimelineItem.Kind.MOMENT)

            sut.edit(first.id)
            sut.requestDeletion(first.id)

            val entry = checkNotNull(sut.momentPage).details.page.entry as MomentEntry.Recorded
            assertEquals(checkNotNull(sut.loaded.deletion).prompt, entry.deletion)
        }

    @Test
    fun `given a first with a photo, when opening it from the timeline, then its photos may not change its date`() =
        runTest {
            val sut = timeline(rig)

            sut.edit(sut.row(TimelineItem.Kind.MOMENT).id)

            val details = checkNotNull(sut.momentPage).details
            assertEquals(listOf("p1"), details.page.photoIDs)
            assertFalse(details.date.photosMayDate)
        }

    @Test
    fun `given a first with no photo, when opening it from the timeline, then a picked photo may date it`() =
        runTest {
            val bare = HomeStub.entry(ProgressEvent.Kind.First("f1"), HomeStub.eleni, TimelineStub.february)
            val sut = timeline(TimelineRig(HomeStub.family, listOf(bare)))

            sut.edit(bare.id)

            assertTrue(checkNotNull(sut.momentPage).details.date.photosMayDate)
        }

    @Test
    fun `given a picked photo, when it is read, then its taken date is asked for only by a first without photos`() =
        runTest {
            val bare = HomeStub.entry(ProgressEvent.Kind.First("f1"), HomeStub.eleni, TimelineStub.february)
            val firstWithout = TimelineRig(HomeStub.family, TimelineStub.familyEvents + bare)
            val sut = timeline(firstWithout)
            val file = PickedFile("content://picker/a")
            val other = PickedFile("content://picker/b")
            val third = PickedFile("content://picker/c")
            firstWithout.photos.bytes[file] = byteArrayOf(1)
            firstWithout.photos.bytes[other] = byteArrayOf(2)
            firstWithout.photos.bytes[third] = byteArrayOf(3)

            sut.edit(sut.row(TimelineItem.Kind.QUEST).id)
            sut.photosPicked(listOf(file))
            runCurrent()
            sut.dismissEditor()
            sut.discardChanges()
            sut.edit(sut.items.first { it.id != bare.id && it.kind == TimelineItem.Kind.MOMENT }.id)
            sut.photosPicked(listOf(other))
            runCurrent()
            sut.dismissEditor()
            sut.discardChanges()
            sut.edit(bare.id)
            sut.photosPicked(listOf(third))
            runCurrent()

            assertEquals(listOf(file to false, other to false, third to true), firstWithout.photos.reads)
        }
}
