package app.dadsaga.presentation.timeline

import app.dadsaga.application.PickedFile
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.shared.UnsavedScope
import app.dadsaga.presentation.shared.UnsavedWork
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

/** The timeline's editor: what closing it asks, and what it waits for and ignores while it saves; Android's own. */
@OptIn(ExperimentalCoroutinesApi::class)
class TimelineEditorTests {
    private val rig = TimelineRig(HomeStub.family)
    private val file = PickedFile("content://picker/a")

    init {
        rig.photos.bytes[file] = byteArrayOf(7)
    }

    @Test
    fun `given an untouched editor, when closing it, then it closes without asking`() =
        runTest {
            val sut = timeline(rig)
            sut.edit(sut.row(TimelineItem.Kind.QUEST).id)

            sut.dismissEditor()

            assertNull(sut.editor)
        }

    @Test
    fun `given a note written, when closing, then it asks, keeping edits, discarding closes`() =
        runTest {
            val sut = timeline(rig)
            val quest = sut.row(TimelineItem.Kind.QUEST)
            sut.edit(quest.id)
            sut.noteChanged("x")

            sut.dismissEditor()
            assertTrue(checkNotNull(sut.editor).isAskingToDiscard)
            sut.keepEditing()
            assertFalse(checkNotNull(sut.editor).isAskingToDiscard)
            assertEquals("x", sut.editor?.journal?.note)

            rig.photos.holds = true
            sut.photosPicked(listOf(file))
            runCurrent()
            sut.dismissEditor()
            sut.discardChanges()
            assertNull(sut.editor)

            rig.photos.release()
            runCurrent()
            assertNull(sut.editor)
            sut.edit(quest.id)
            assertEquals("", sut.editor?.journal?.note)
            assertTrue(
                sut.editor
                    ?.journal
                    ?.photos
                    ?.items
                    .orEmpty()
                    .isEmpty(),
            )
        }

    @Test
    fun `given a photo on its way, when saving, then it waits for the photo`() =
        runTest {
            val sut = timeline(rig)
            sut.edit(sut.row(TimelineItem.Kind.QUEST).id)
            rig.photos.holds = true
            sut.photosPicked(listOf(file))
            runCurrent()
            assertFalse(checkNotNull(sut.editor).journal.canRecord)

            sut.saveJournal()
            runCurrent()
            assertTrue(rig.log.journals.isEmpty())
            assertNotNull(sut.editor)

            rig.photos.release()
            runCurrent()
            sut.saveJournal()
            runCurrent()
            assertEquals(1, rig.log.journals.size)
            assertNull(sut.editor)
        }

    @Test
    fun `given a save under way, when the dad edits or closes, then nothing changes until it ends`() =
        runTest {
            val sut = timeline(rig)
            sut.edit(sut.row(TimelineItem.Kind.QUEST).id)
            sut.noteChanged("a")
            rig.log.holdWrites()

            sut.saveJournal()
            runCurrent()
            assertTrue(sut.loaded.isSaving)
            sut.noteChanged("b")
            sut.photosPicked(listOf(file))
            sut.dismissEditor()
            sut.discardChanges()
            runCurrent()

            assertEquals("a", sut.editor?.journal?.note)
            assertTrue(rig.photos.reads.isEmpty())
            assertFalse(checkNotNull(sut.editor).isAskingToDiscard)

            sut.saveJournal() // a second tap writes once
            rig.log.release()
            runCurrent()
            assertNull(sut.editor)
            assertFalse(sut.loaded.isSaving)
            assertEquals(listOf("a"), rig.log.journals.map { it.first })
        }

    @Test
    fun `given a failed save, when it ends, then the editor keeps its draft whole and says so`() =
        runTest {
            val sut = timeline(rig)
            sut.edit(sut.row(TimelineItem.Kind.QUEST).id)
            sut.noteChanged("x")
            sut.photosPicked(listOf(file))
            runCurrent()
            val draft = checkNotNull(sut.editor).journal
            rig.log.failFromNowOn()

            sut.saveJournal()
            runCurrent()

            assertEquals(Strings.saveFailed, sut.editor?.error)
            assertEquals(draft, sut.editor?.journal)
            assertFalse(sut.loaded.isSaving)
            assertEquals(3, sut.items.size)
        }

    @Test
    fun `given a first's date moved, when closing, then it asks as for unsaved changes`() =
        runTest {
            val sut = timeline(rig)
            sut.edit(sut.row(TimelineItem.Kind.MOMENT).id)
            assertFalse(checkNotNull(sut.editor).hasUnsavedChanges)

            sut.setMomentDay(TimelineStub.january.atZone(ZoneOffset.UTC).toLocalDate())
            assertTrue(checkNotNull(sut.editor).hasUnsavedChanges)
            sut.dismissEditor()

            assertTrue(checkNotNull(sut.editor).isAskingToDiscard)
        }

    @Test
    fun `given any recorded entry opened, then it has nothing unsaved`() =
        runTest {
            val sut = timeline(rig)

            for (item in sut.items) {
                sut.edit(item.id)
                assertFalse(checkNotNull(sut.editor).hasUnsavedChanges, "${item.kind} opened with changes")
                sut.dismissEditor()
                assertNull(sut.editor)
            }
        }

    @Test
    fun `given a save that ends, when its read is under way, then the editor stays, saving, until the read shows it`() =
        runTest {
            val sut = timeline(rig)
            sut.edit(sut.row(TimelineItem.Kind.QUEST).id)
            sut.noteChanged("x")
            val read = rig.log.holdNextRead()

            sut.saveJournal()
            runCurrent()
            assertNotNull(sut.editor)
            assertTrue(sut.loaded.isSaving)

            read.release()
            runCurrent()
            assertNull(sut.editor)
            assertFalse(sut.loaded.isSaving)
        }

    @Test
    fun `given an editor open, when another entry is opened, then the open one stays with its draft`() =
        runTest {
            val sut = timeline(rig)
            val quest = sut.row(TimelineItem.Kind.QUEST)
            sut.edit(quest.id)
            sut.noteChanged("x")

            sut.edit(sut.row(TimelineItem.Kind.BOSS).id)

            assertEquals(quest.id, (sut.editor?.page as? EditorPage.Journal)?.entryID)
            assertEquals("x", sut.editor?.journal?.note)
        }

    @Test
    fun `given the editor, when it has changes or saves, then links are held, and not once saved or discarded`() =
        runTest {
            val work = UnsavedWork()
            val sut = timeline(rig, unsavedWork = work)
            val quest = sut.row(TimelineItem.Kind.QUEST).id
            sut.edit(quest)
            runCurrent()
            assertTrue(work.held.value.isEmpty())
            sut.noteChanged("x")
            runCurrent()
            assertEquals(setOf(UnsavedScope.TIMELINE), work.held.value)

            sut.dismissEditor()
            sut.discardChanges()
            runCurrent()
            assertTrue(work.held.value.isEmpty())

            sut.edit(quest)
            sut.noteChanged("y")
            rig.log.holdWrites()
            sut.saveJournal()
            runCurrent()
            assertTrue(work.held.value.isNotEmpty())
            rig.log.release()
            runCurrent()
            assertTrue(work.held.value.isEmpty())
        }

    @Test
    fun `given a clean editor or a deletion's question, when a link takes the dad away, then it is gone on return`() =
        runTest {
            val sut = timeline(rig)
            val quest = sut.row(TimelineItem.Kind.QUEST).id
            sut.edit(quest)
            rig.leave()
            runCurrent()
            assertNull(sut.editor)

            rig.appear()
            runCurrent()
            sut.requestDeletion(quest)
            rig.leave()
            runCurrent()
            assertNull(sut.loaded.deletion)
        }

    @Test
    fun `given a deletion that failed, when a link takes the dad away, then its alert is gone on return`() =
        runTest {
            val sut = timeline(rig)
            rig.log.failFromNowOn()
            sut.confirmDeletion(sut.row(TimelineItem.Kind.QUEST).id)
            runCurrent()
            assertEquals(Strings.deleteFailed, sut.loaded.alert)

            rig.leave()
            runCurrent()

            assertNull(sut.loaded.alert)
        }
}
