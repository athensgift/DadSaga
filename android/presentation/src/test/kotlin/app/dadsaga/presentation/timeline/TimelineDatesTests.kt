package app.dadsaga.presentation.timeline

import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.shared.EntryDateWindow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** The date row of a quest's or a boss's editor (ADR-0147), iOS's `TimelineViewModelTests+Dates`. */
@OptIn(ExperimentalCoroutinesApi::class)
class TimelineDatesTests {
    private val rig = TimelineRig(HomeStub.family)
    private val birth: LocalDate =
        HomeStub.niko.birthDay?.let { LocalDate.of(it.year, it.month, it.day) } ?: error("no birth")
    private val today: LocalDate = TimelineStub.now.atZone(ZoneOffset.UTC).toLocalDate()
    private val opened: LocalDate = TimelineStub.january.atZone(ZoneOffset.UTC).toLocalDate()

    private val TimelineViewModel.page: EditorPage.Journal
        get() = editor?.page as? EditorPage.Journal ?: error("No quest or boss open")

    @Test
    fun `given a quest, when its editor opens, then it offers its own day and any day from the birth to today`() =
        runTest {
            val sut = timeline(rig)

            sut.edit(sut.row(TimelineItem.Kind.QUEST).id)

            assertEquals(opened, sut.page.day)
            assertEquals(EntryDateWindow(birth, today), sut.page.window)
        }

    @Test
    fun `given an entry older than the birth, when its editor opens, then its own day stays offered`() {
        val old =
            TimelineStub.quest.copy(
                date =
                    HomeStub.niko.birthDay!!
                        .start(ZoneOffset.UTC)
                        .minusSeconds(86_400 * 3),
            )

        val window = EntryDateWindow.of(false, HomeStub.niko, TimelineStub.now, ZoneOffset.UTC, current = old.date)

        assertEquals(birth.minusDays(3), window.earliestDay)
    }

    @Test
    fun `given a moved date, when saving, then the entry sits in another month and its note stays`() =
        runTest {
            val sut = timeline(rig)
            val quest = sut.row(TimelineItem.Kind.QUEST)
            sut.edit(quest.id)

            sut.setJournalDay(LocalDate.of(1970, 3, 3))
            sut.saveJournal()
            runCurrent()

            assertNull(sut.editor)
            val section = sut.content.sections.single { section -> section.items.any { it.id == quest.id } }
            assertEquals("1970-03", section.id)
            assertEquals(
                LocalDate.of(1970, 3, 3),
                rig.stores.progress
                    .fetchEvents()
                    .first { it.id == quest.id }
                    .date
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate(),
            )
        }

    @Test
    fun `given the day left alone, when saving a corrected note, then the date is the entry's own to the second`() =
        runTest {
            val sut = timeline(rig)
            sut.edit(sut.row(TimelineItem.Kind.QUEST).id)
            sut.noteChanged("corrected")

            sut.saveJournal()
            runCurrent()

            assertEquals(listOf(TimelineStub.quest.date), rig.log.journalDates)
        }

    @Test
    fun `given only the date moved, when closing, then it asks first, and the day back is no change`() =
        runTest {
            val sut = timeline(rig)
            sut.edit(sut.row(TimelineItem.Kind.BOSS).id)

            sut.setJournalDay(opened.minusDays(1))
            assertTrue(checkNotNull(sut.editor).hasUnsavedChanges)
            sut.dismissEditor()
            assertTrue(checkNotNull(sut.editor).isAskingToDiscard)
            sut.keepEditing()
            sut.setJournalDay(sut.page.openedDay)
            assertFalse(checkNotNull(sut.editor).hasUnsavedChanges)
            sut.dismissEditor()

            assertNull(sut.editor)
        }

    @Test
    fun `given a refused date, when saving, then the editor stays with its error and the entry is unchanged`() =
        runTest {
            val sut = timeline(rig)
            sut.edit(sut.row(TimelineItem.Kind.QUEST).id)
            // Before the child's birth: the row does not offer it, and the use case refuses it all the same.
            sut.setJournalDay(birth.minusDays(40))

            sut.saveJournal()
            runCurrent()

            assertEquals(Strings.saveFailed, sut.editor?.error)
            assertEquals(
                TimelineStub.quest,
                rig.stores.progress
                    .fetchEvents()
                    .first { it.id == TimelineStub.quest.id },
            )
        }
}
