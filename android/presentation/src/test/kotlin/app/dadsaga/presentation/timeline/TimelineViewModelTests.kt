package app.dadsaga.presentation.timeline

import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.shared.EntryDeletionPrompt
import app.dadsaga.presentation.shared.MomentPageMaker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.YearMonth
import java.time.ZoneOffset

/** The timeline's rows, filters, questions and journal editor, iOS's `TimelineViewModelTests`, and its generation. */
@OptIn(ExperimentalCoroutinesApi::class)
class TimelineViewModelTests {
    private val january = TimelineStub.january
    private val events = TimelineStub.familyEvents
    private val rig = TimelineRig(HomeStub.family, events)

    private fun subtitle(vararg parts: LocalizedText) = LocalizedText.Joined(parts.toList(), " · ")

    private fun day(instant: java.time.Instant) = LocalizedText.DayMonth(instant.atZone(ZoneOffset.UTC).toLocalDate())

    @Test
    fun `given two children's events, when appearing, then months are sections, newest first, with child names`() =
        runTest {
            val sut = timeline(rig)

            val content = sut.content
            assertEquals(listOf(null, HomeStub.niko.id, HomeStub.eleni.id), content.filters.map { it.id })
            assertEquals(
                listOf(Strings.all, LocalizedText.Verbatim("Νίκος"), LocalizedText.Verbatim("Ελένη")),
                content.filters.map { it.title },
            )
            assertEquals(
                listOf(LocalizedText.MonthYear(YearMonth.of(1970, 2)), LocalizedText.MonthYear(YearMonth.of(1970, 1))),
                content.sections.map { it.title },
            )
            val february = content.sections.first()
            val steps = HomeStub.catalog.firsts.first { it.id == "f1" }
            assertEquals(
                listOf(MomentPageMaker.title(steps), LocalizedText.Bilingual("Αφεντικό", "Boss")),
                february.items.map { it.title },
            )
            assertEquals(listOf(TimelineItem.Kind.MOMENT, TimelineItem.Kind.BOSS), february.items.map { it.kind })
            assertEquals(listOf("p1"), february.items.first().photoIDs)
            assertEquals(Strings.photosCount(1), february.items.first().photoCount)
            assertNull(february.items.last().photoCount)
            assertEquals(
                subtitle(LocalizedText.Verbatim("Ελένη"), day(TimelineStub.february), LocalizedText.Verbatim("πρώτα")),
                february.items.first().subtitle,
            )
            assertEquals(
                subtitle(
                    LocalizedText.Verbatim("Νίκος"),
                    day(TimelineStub.february.minusSeconds(86_400)),
                    LocalizedText.Bilingual("β", "b"),
                ),
                february.items.last().subtitle,
            )
            assertEquals(
                listOf(TimelineItem.Kind.QUEST),
                content.sections
                    .last()
                    .items
                    .map { it.kind },
            )
        }

    @Test
    fun `given two children, when filtering by one, then only their events show, without their name`() =
        runTest {
            val sut = timeline(rig)

            sut.select(HomeStub.eleni.id)

            assertEquals(HomeStub.eleni.id, sut.content.selectedFilter)
            assertEquals(listOf(TimelineItem.Kind.MOMENT), sut.items.map { it.kind })
            assertEquals(
                subtitle(day(TimelineStub.february), LocalizedText.Verbatim("πρώτα")),
                sut.items.single().subtitle,
            )

            sut.select(null)
            assertEquals(3, sut.items.size)
        }

    @Test
    fun `given one child, when appearing, then there are no filters and no child names`() =
        runTest {
            val one = TimelineRig(HomeStub.profile, listOf(TimelineStub.quest))
            val sut = timeline(one)

            assertTrue(sut.content.filters.isEmpty())
            assertEquals(subtitle(day(january)), sut.items.single().subtitle)
        }

    @Test
    fun `given nothing done yet, when appearing, then it is loaded with no sections`() =
        runTest {
            val sut = timeline(TimelineRig(HomeStub.profile, emptyList()))

            assertTrue(sut.content.sections.isEmpty())
            assertTrue(sut.content.filters.isEmpty())
        }

    @Test
    fun `given a boss entry with a note, when appearing, then the badge and the note are both in the subtitle`() =
        runTest {
            val boss = HomeStub.entry(ProgressEvent.Kind.Boss("b1"), note = "δύσκολη νύχτα", date = january)
            val sut = timeline(TimelineRig(HomeStub.profile, listOf(boss)))

            assertEquals(
                subtitle(day(january), LocalizedText.Bilingual("β", "b"), LocalizedText.Verbatim("δύσκολη νύχτα")),
                sut.items.single().subtitle,
            )
        }

    @Test
    fun `given a first with a photo and a note, when asking to delete it, then the prompt warns they go too`() =
        runTest {
            val sut = timeline(rig)

            sut.requestDeletion(sut.row(TimelineItem.Kind.MOMENT).id)

            val deletion = checkNotNull(sut.loaded.deletion)
            assertEquals(Strings.deleteFromTimelineQuestion, deletion.prompt.title)
            assertEquals(
                LocalizedText.Joined(listOf(Strings.deleteEntryPhotosNoteWarning, Strings.titleKeptNote), " "),
                deletion.prompt.message,
            )
        }

    @Test
    fun `given a quest with photos, a boss with a note and a first, when asking to delete them, then each warns`() =
        runTest {
            val quest = HomeStub.entry(ProgressEvent.Kind.Quest("q1"), date = january).copy(photoIDs = listOf("a", "b"))
            val boss = HomeStub.entry(ProgressEvent.Kind.Boss("b1"), date = january, note = "δύσκολη νύχτα")
            val first = HomeStub.entry(ProgressEvent.Kind.First("f1"), date = january)
            val sut = timeline(TimelineRig(HomeStub.profile, listOf(quest, boss, first)))

            sut.requestDeletion(quest.id)
            assertEquals(EntryDeletionPrompt.of(hasPhotos = true, hasNote = false), sut.loaded.deletion?.prompt)
            sut.requestDeletion(boss.id)
            assertEquals(
                EntryDeletionPrompt.of(hasPhotos = false, hasNote = true, isBoss = true),
                sut.loaded.deletion?.prompt,
            )
            assertEquals(
                LocalizedText.Joined(listOf(Strings.deleteEntryNoteWarning, Strings.badgeRemovedWarning), " "),
                sut.loaded.deletion
                    ?.prompt
                    ?.message,
            )
            sut.requestDeletion(first.id)
            assertEquals(EntryDeletionPrompt.of(hasPhotos = false, hasNote = false), sut.loaded.deletion?.prompt)
            assertEquals(
                LocalizedText.Joined(listOf(Strings.titleKeptNote), " "),
                sut.loaded.deletion
                    ?.prompt
                    ?.message,
            )
        }

    @Test
    fun `given a quest entry, when deleting it and confirming, then it leaves the timeline`() =
        runTest {
            val sut = timeline(rig)
            val quest = sut.row(TimelineItem.Kind.QUEST)

            sut.requestDeletion(quest.id)
            val id = checkNotNull(sut.loaded.deletion).id
            sut.cancelDeletion() // what the dialog does to its state before the button's action runs
            sut.confirmDeletion(id)
            runCurrent()

            assertNull(sut.loaded.deletion)
            assertNull(sut.loaded.alert)
            assertEquals(listOf(quest.id), rig.log.deleted)
            assertEquals(listOf(TimelineItem.Kind.MOMENT, TimelineItem.Kind.BOSS), sut.items.map { it.kind })
        }

    @Test
    fun `given a deletion under way, when Delete is tapped again, then the entry is deleted once`() =
        runTest {
            val sut = timeline(rig)
            val quest = sut.row(TimelineItem.Kind.QUEST)

            sut.requestDeletion(quest.id)
            sut.confirmDeletion(quest.id)
            sut.confirmDeletion(quest.id) // a second tap before the dialog leaves
            runCurrent()

            assertEquals(listOf(quest.id), rig.log.deleted)
            assertNull(sut.loaded.alert)
        }

    @Test
    fun `given a deletion that fails, when confirmed, then an alert says so and the entry stays`() =
        runTest {
            val sut = timeline(rig)
            val quest = sut.row(TimelineItem.Kind.QUEST)
            rig.log.failFromNowOn()

            sut.requestDeletion(quest.id)
            sut.confirmDeletion(quest.id)
            runCurrent()

            assertEquals(Strings.deleteFailed, sut.loaded.alert)
            assertEquals(3, sut.items.size)
            sut.dismissAlert()
            assertNull(sut.loaded.alert)
        }

    @Test
    fun `given a change's read under way, when the tab's newer read fails, then it says so as the change's would`() =
        runTest {
            val sut = timeline(rig)
            val quest = sut.row(TimelineItem.Kind.QUEST)
            val changeRead = rig.log.holdNextRead()
            sut.confirmDeletion(quest.id)
            runCurrent() // deleted; its read waits

            rig.log.failReadsFromNowOn()
            rig.leave()
            rig.appear()
            runCurrent()
            changeRead.release()
            runCurrent()

            assertTrue(sut.state.value is TimelineViewState.Failed)
        }

    @Test
    fun `given a delete question, when cancelling and reading again, then nothing is deleted`() =
        runTest {
            val sut = timeline(rig)

            sut.requestDeletion(sut.row(TimelineItem.Kind.QUEST).id)
            sut.cancelDeletion()
            rig.leave()
            rig.appear()
            runCurrent()

            assertNull(sut.loaded.deletion)
            assertTrue(rig.log.deleted.isEmpty())
            assertEquals(3, sut.items.size)
        }

    @Test
    fun `given a quest entry, when adding a note from the timeline, then the row shows it`() =
        runTest {
            val sut = timeline(rig)
            val quest = sut.row(TimelineItem.Kind.QUEST)

            sut.edit(quest.id)
            val page = sut.editor?.page as EditorPage.Journal
            assertEquals(LocalizedText.Bilingual("Αποστολή", "Quest"), page.title)
            assertEquals("", sut.editor?.journal?.note)
            sut.noteChanged("γέλασε πολύ")
            sut.saveJournal()
            runCurrent()

            assertNull(sut.editor)
            assertEquals(
                subtitle(LocalizedText.Verbatim("Νίκος"), day(january), LocalizedText.Verbatim("γέλασε πολύ")),
                sut.row(TimelineItem.Kind.QUEST).subtitle,
            )
        }

    @Test
    fun `given an entry with two photos, when adding one and making it the cover, then it is saved first`() =
        runTest {
            val quest = HomeStub.entry(ProgressEvent.Kind.Quest("q1"), date = january).copy(photoIDs = listOf("a", "b"))
            val one = TimelineRig(HomeStub.profile, listOf(quest))
            val sut = timeline(one)
            assertEquals(listOf("a", "b"), sut.items.single().photoIDs)

            sut.edit(quest.id)
            val file = app.dadsaga.application.PickedFile("content://picker/new")
            one.photos.bytes[file] = byteArrayOf(1)
            sut.photosPicked(listOf(file))
            runCurrent()
            sut.makeCover(
                checkNotNull(sut.editor)
                    .journal.photos.items
                    .last()
                    .key,
            )
            sut.removePhoto("b")
            sut.saveJournal()
            runCurrent()

            val saved =
                one.stores.progress
                    .fetchEvents()
                    .single()
                    .photoIDs
            assertEquals(2, saved.size)
            assertEquals("a", saved.last())
            assertTrue(saved.first() != "a" && saved.first() != "b")
            assertEquals(Strings.photosCount(2), sut.items.single().photoCount)
        }

    @Test
    fun `given the tab, when it shows, then it reads each time, the same true twice once, false none`() =
        runTest {
            val sut = timeline(rig, appearing = false)
            assertEquals(0, rig.log.reads)
            assertTrue(sut.state.value is TimelineViewState.Loading)

            rig.appear()
            runCurrent()
            assertEquals(1, rig.log.reads)

            rig.appear() // a recreation of the Activity re-emits the same value
            runCurrent()
            assertEquals(1, rig.log.reads)

            rig.leave()
            runCurrent()
            assertEquals(1, rig.log.reads)

            rig.appear()
            runCurrent()
            assertEquals(2, rig.log.reads)
        }

    @Test
    fun `given a read still under way, when a newer read ends first, then the older one cannot overwrite it`() =
        runTest {
            val sut = timeline(rig)
            val quest = sut.row(TimelineItem.Kind.QUEST)
            val older = rig.log.holdNextRead()
            rig.leave()
            rig.appear()
            runCurrent() // the read has taken the three entries, and waits

            sut.confirmDeletion(quest.id)
            runCurrent() // the deletion's own read shows two
            assertEquals(2, sut.items.size)

            older.release()
            runCurrent()

            assertEquals(listOf(TimelineItem.Kind.MOMENT, TimelineItem.Kind.BOSS), sut.items.map { it.kind })
        }

    @Test
    fun `given a filter on a child, when the child is gone from the profile, then the timeline goes back to all`() =
        runTest {
            val sut = timeline(rig)
            sut.select(HomeStub.eleni.id)
            assertEquals(HomeStub.eleni.id, sut.content.selectedFilter)

            rig.stores.profiles.seed(HomeStub.profile)
            rig.leave()
            rig.appear()
            runCurrent()

            assertNull(sut.content.selectedFilter)
            assertTrue(sut.content.filters.isEmpty())
            assertEquals(listOf(TimelineItem.Kind.BOSS, TimelineItem.Kind.QUEST), sut.items.map { it.kind })
        }
}
