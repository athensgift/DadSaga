package app.dadsaga.presentation.timeline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.PrimaryButton
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.DiscardQuestion
import app.dadsaga.presentation.shared.EntryDateRow
import app.dadsaga.presentation.shared.GuardedSheet
import app.dadsaga.presentation.shared.HidingSheet
import app.dadsaga.presentation.shared.JournalNoteField
import app.dadsaga.presentation.shared.JournalPhotosField
import app.dadsaga.presentation.shared.MomentEntry
import app.dadsaga.presentation.shared.MomentPageView
import app.dadsaga.presentation.shared.PhotoLoader
import app.dadsaga.presentation.shared.PhotoSource
import app.dadsaga.presentation.shared.PhotoViewerContent
import app.dadsaga.presentation.shared.PhotoViewerRequest
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.SheetError
import app.dadsaga.presentation.shared.SheetTopRow
import app.dadsaga.presentation.shared.text

/** iOS's `ProgressView` beside Save, at the caption's size. */
private const val PROGRESS_SIDE = 24

/**
 * The entry open to edit (ADR-0105 §5), a [GuardedSheet] on the background ground: a quest's or a boss's date, note
 * and photos under its title, or a first's own page as home's, Delete included. Close, Back, the scrim and a swipe
 * close
 * it, or ask first with unsaved changes; while it saves nothing closes it. Saving records nothing new (ADR-0050 §2).
 */
@Composable
internal fun TimelineEditorHost(
    editor: TimelineEditor?,
    isSaving: Boolean,
    photos: PhotoLoader,
    actions: TimelineActions,
) {
    HidingSheet(editor, { it.page.key }) { drawn, isOpen, onGone ->
        val saving = isSaving && isOpen
        GuardedSheet(
            isOpen = isOpen,
            isSaving = isSaving,
            hasUnsavedChanges = drawn.hasUnsavedChanges,
            onDismiss = actions::dismissEditor,
            onGone = onGone,
            containerColor = DSColor.background,
            photos = photos,
            viewer = { viewerContent(drawn, it) },
            question =
                if (drawn.isAskingToDiscard) {
                    DiscardQuestion(
                        onDiscard = actions::discardChanges,
                        onKeepEditing = actions::keepEditing,
                        // The entry is recorded already: Save in the question changes it, records nothing.
                        onSave = if (drawn.page is EditorPage.Moment) actions::saveMoment else actions::saveJournal,
                        canSave = drawn.journal.canRecord,
                    )
                } else {
                    null
                },
        ) { onOpen ->
            SheetTopRow(R.drawable.symbol_close, Strings.close.text(), drawn.page.title.text(), !saving) {
                actions.dismissEditor()
            }
            Column(
                // Full height, as iOS's large sheet, whatever the entry's length.
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (val page = drawn.page) {
                    is EditorPage.Journal -> {
                        JournalEditor(page, drawn, saving, photos, actions, onOpen)
                    }

                    is EditorPage.Moment -> {
                        val details = page.details
                        MomentPageView(
                            details.page,
                            details.date,
                            drawn.journal,
                            drawn.error,
                            saving,
                            photos,
                            actions,
                            onOpen,
                        )
                    }
                }
            }
        }
    }
}

/**
 * A quest's or a boss's note and photos, then its date, open as iOS's editor has no fold, then "Couldn't save" and
 * Save, with a
 * progress ring while it saves. Save waits while a photo is on its way.
 */
@Suppress("LongParameterList") // The page, the editor, the saving flag, the photos, the actions and the viewer.
@Composable
private fun JournalEditor(
    page: EditorPage.Journal,
    editor: TimelineEditor,
    saving: Boolean,
    photos: PhotoLoader,
    actions: TimelineActions,
    onOpen: (PhotoViewerRequest) -> Unit,
) {
    val journal = editor.journal
    Column(
        Modifier
            .widthIn(max = ReadableWidth + (DSSpacing.m * 2).dp)
            .fillMaxWidth()
            .padding(start = DSSpacing.m.dp, end = DSSpacing.m.dp, bottom = DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
    ) {
        JournalPhotosField(journal, page.title, photos, actions, enabled = !saving, onOpen)
        // The sheet draws on the background: the note on the surface.
        JournalNoteField(journal.note, actions, DSColor.surface, enabled = !saving)
        EntryDateRow(page.window, page.day, actions::setJournalDay, enabled = !saving)
        Column(
            Modifier.fillMaxWidth().padding(top = DSSpacing.s.dp),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SheetError(editor.error?.text())
            PrimaryButton(Strings.save.text(), onClick = actions::saveJournal, enabled = !saving && journal.canRecord)
            if (saving) CircularProgressIndicator(Modifier.size(PROGRESS_SIDE.dp))
        }
    }
}

/** The page's title: the quest's or the boss's, or "👣 First steps". */
private val EditorPage.title: LocalizedText
    get() =
        when (this) {
            is EditorPage.Journal -> title
            is EditorPage.Moment -> details.page.title
        }

/** The entry the editor is about: a new one is a new sheet. */
private val EditorPage.key: Any
    get() =
        when (this) {
            is EditorPage.Journal -> entryID
            is EditorPage.Moment -> (details.page.entry as? MomentEntry.Recorded)?.momentID ?: details.page.title
        }

/** The editor's one viewer: its draft's photos by their keys, else the stored ones. */
private fun viewerContent(
    editor: TimelineEditor,
    request: PhotoViewerRequest,
): PhotoViewerContent {
    val drafts =
        editor.journal.photos.items
            .associate { it.key to it.source }
    return PhotoViewerContent.of(
        editor.page.title,
        request.keys.map { drafts[it] ?: PhotoSource.Stored(it) },
        request.startIndex,
    )
}
