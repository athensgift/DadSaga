package app.dadsaga.presentation.shared

import app.dadsaga.application.CameraShot
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

/** A quest or boss sheet's draft (ADR-0103 §9): what counts as unsaved, what it records, and its notes. */
class JournalDraftTests {
    private val shot = CameraShot(UUID(0, 1), "content://app.dadsaga.camera/shot")

    private fun photo(value: Int) = PickedPhoto(byteArrayOf(value.toByte()))

    @Test
    fun `given a note, a photo or a load, when asked, then the draft has something to lose`() {
        assertFalse(JournalDraft().hasUnsavedChanges)
        assertTrue(JournalDraft().withNote(" ").hasUnsavedChanges)
        assertTrue(JournalDraft().finishLoading(0, listOf(photo(1)), 1).hasUnsavedChanges)
        assertTrue(JournalDraft().startLoading(1).hasUnsavedChanges)
    }

    @Test
    fun `given only notes or an open camera, when asked, then there is nothing to lose`() {
        val unread = JournalDraft().startLoading(2).finishLoading(2, emptyList(), picked = 2)
        assertEquals(2, unread.unreadCount)
        assertFalse(unread.hasUnsavedChanges)
        assertFalse(JournalDraft().shotFailed().hasUnsavedChanges)
        assertFalse(JournalDraft().withCamera(shot).hasUnsavedChanges)
    }

    @Test
    fun `given a note and picked photos, when recorded, then the input has the note and the bytes in order`() {
        val draft = JournalDraft(note = "  first bath  ").finishLoading(0, listOf(photo(1), photo(2)), 2)
        val input = draft.input()
        assertEquals("  first bath  ", input.note)
        assertEquals(listOf<Byte>(1, 2), input.photos.map { it[0] })
    }

    @Test
    fun `given the notes, when a photo is edited, then they clear`() {
        val unread = JournalDraft().finishLoading(0, listOf(photo(1), photo(2)), picked = 3)
        assertEquals(1, unread.unreadCount)
        val key =
            unread.photos.items
                .last()
                .key
        assertEquals(0, unread.makeCover(key).unreadCount)
        assertEquals(0, unread.remove(key).unreadCount)
        assertEquals(0, unread.startLoading(1).unreadCount)
        val failed = JournalDraft().shotFailed()
        assertTrue(failed.cameraFailed)
        assertFalse(failed.startLoading(1).cameraFailed)
        assertFalse(failed.withCamera(shot).cameraFailed)
    }

    @Test
    fun `given a camera request, when launched and ended, then it is marked, then gone`() {
        val asked = JournalDraft().withCamera(shot)
        assertEquals(CameraRequest(shot), asked.camera)
        assertTrue(asked.cameraLaunched().camera?.isLaunched == true)
        assertNull(asked.cameraLaunched().cameraEnded().camera)
    }

    @Test
    fun `given a recorded entry's note and photos, when opened unchanged, then nothing is unsaved`() {
        val saved = JournalDraft.saved("στο μπάνιο", listOf("a", "b"))
        assertFalse(saved.hasUnsavedChanges)
        assertFalse(saved.withNote("στο μπάνιο").hasUnsavedChanges)
        assertEquals(emptyList<ByteArray>(), saved.input().photos)
    }

    @Test
    fun `given a recorded entry, when a photo goes, moves, comes, or the note changes, then it is unsaved`() {
        val saved = JournalDraft.saved("", listOf("a", "b"))
        assertTrue(saved.remove("a").hasUnsavedChanges)
        assertTrue(saved.makeCover("b").hasUnsavedChanges)
        assertTrue(saved.finishLoading(0, listOf(photo(1)), 1).hasUnsavedChanges)
        assertTrue(saved.withNote("x").hasUnsavedChanges)
    }
}
