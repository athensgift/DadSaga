package app.dadsaga.presentation.shared

import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * "Delete from the timeline?", iOS's `deleteQuestionSaysWhatGoes` and `warnsAboutAnyJournal`: what goes with it, then
 * what stays, and for a boss that its badge goes.
 */
class EntryDeletionPromptTests {
    private fun message(vararg parts: LocalizedText) = LocalizedText.Joined(parts.toList(), " ")

    @Test
    fun `given photos and a note, when asked, then both go`() {
        val sut = EntryDeletionPrompt.of(hasPhotos = true, hasNote = true)
        assertEquals(Strings.deleteFromTimelineQuestion, sut.title)
        assertEquals(message(Strings.deleteEntryPhotosNoteWarning, Strings.titleKeptNote), sut.message)
    }

    @Test
    fun `given photos alone, when asked, then the photos go`() {
        assertEquals(
            message(Strings.deleteEntryPhotosWarning, Strings.titleKeptNote),
            EntryDeletionPrompt.of(hasPhotos = true, hasNote = false).message,
        )
    }

    @Test
    fun `given a note alone, when asked, then the note goes`() {
        assertEquals(
            message(Strings.deleteEntryNoteWarning, Strings.titleKeptNote),
            EntryDeletionPrompt.of(hasPhotos = false, hasNote = true).message,
        )
    }

    @Test
    fun `given neither, when asked, then it says only that his title stays`() {
        assertEquals(
            message(Strings.titleKeptNote),
            EntryDeletionPrompt.of(hasPhotos = false, hasNote = false).message,
        )
    }

    @Test
    fun `given a boss, when asked, then its badge goes after the journal it has`() {
        for ((hasPhotos, hasNote) in listOf(true to true, true to false, false to true, false to false)) {
            val journal =
                when {
                    hasPhotos && hasNote -> Strings.deleteEntryPhotosNoteWarning
                    hasPhotos -> Strings.deleteEntryPhotosWarning
                    hasNote -> Strings.deleteEntryNoteWarning
                    else -> null
                }
            assertEquals(
                LocalizedText.Joined(listOfNotNull(journal, Strings.badgeRemovedWarning), " "),
                EntryDeletionPrompt.of(hasPhotos, hasNote, isBoss = true).message,
                "photos $hasPhotos, note $hasNote",
            )
        }
    }
}
