package app.dadsaga.presentation.shared

import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** "Delete from the timeline?" for a first, iOS's `deleteQuestionSaysWhatGoes`: what goes with it, then what stays. */
class MomentDeletionPromptTests {
    private fun message(vararg parts: LocalizedText) = LocalizedText.Joined(parts.toList(), " ")

    @Test
    fun `given photos and a note, when asked, then both go`() {
        val sut = MomentDeletionPrompt.of(hasPhotos = true, hasNote = true)
        assertEquals(Strings.deleteFromTimelineQuestion, sut.title)
        assertEquals(message(Strings.deleteEntryPhotosNoteWarning, Strings.titleKeptNote), sut.message)
    }

    @Test
    fun `given photos alone, when asked, then the photos go`() {
        assertEquals(
            message(Strings.deleteEntryPhotosWarning, Strings.titleKeptNote),
            MomentDeletionPrompt.of(hasPhotos = true, hasNote = false).message,
        )
    }

    @Test
    fun `given a note alone, when asked, then the note goes`() {
        assertEquals(
            message(Strings.deleteEntryNoteWarning, Strings.titleKeptNote),
            MomentDeletionPrompt.of(hasPhotos = false, hasNote = true).message,
        )
    }

    @Test
    fun `given neither, when asked, then it says only that his title stays`() {
        assertEquals(
            message(Strings.titleKeptNote),
            MomentDeletionPrompt.of(hasPhotos = false, hasNote = false).message,
        )
    }
}
