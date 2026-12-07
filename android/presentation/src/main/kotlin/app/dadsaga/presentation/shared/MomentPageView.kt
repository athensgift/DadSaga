package app.dadsaga.presentation.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.PrimaryButton
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings

/**
 * A first's page (ADR-0104 §2), iOS's `MomentDetailsStep`: its photos, the note, the date row and Save, the journal
 * open as iOS's page has no fold. A recorded first also has Delete, which asks first. No heading, no line, no "Not now"
 * and no XP (ADR-0006, ADR-0055). Everything waits while the sheet saves. Home's sheet and the timeline's editor draw
 * it alike (ADR-0105 §4).
 *
 * @param onOpen a photo tapped: the sheet's viewer opens at it.
 */
@Suppress("LongParameterList") // The page, its draft, its error, the saving flag, the photos and the actions.
@Composable
internal fun MomentPageView(
    page: MomentPage,
    date: EntryDateDraft,
    journal: JournalDraft,
    error: LocalizedText?,
    saving: Boolean,
    photos: PhotoLoader,
    actions: MomentPageActions,
    onOpen: (PhotoViewerRequest) -> Unit,
) {
    val day =
        date
            .date(journal.photos)
            .atZone(page.zone)
            .toLocalDate()
    Column(
        Modifier
            .widthIn(max = ReadableWidth + (DSSpacing.m * 2).dp)
            .fillMaxWidth()
            .padding(start = DSSpacing.m.dp, end = DSSpacing.m.dp, bottom = DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
    ) {
        JournalPhotosField(journal, page.title, photos, actions, enabled = !saving, onOpen)
        // The page draws on the background: the note on the surface.
        JournalNoteField(
            journal.note,
            actions,
            DSColor.surface,
            enabled = !saving,
            placeholder = Strings.whatHappenedOptional,
        )
        DateRow(
            Strings.whenDidItHappen.text(),
            day,
            page.latestDay,
            actions::setMomentDay,
            earliestDay = page.earliestDay,
            caption = if (date.isFromPhoto(journal.photos)) Strings.dateFromYourPhoto else null,
            enabled = !saving,
        )
        Column(
            Modifier.fillMaxWidth().padding(top = DSSpacing.s.dp),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SheetError(error?.text())
            PrimaryButton(Strings.save.text(), onClick = actions::saveMoment, enabled = !saving && journal.canRecord)
            if (saving) CircularProgressIndicator(Modifier.size(PROGRESS_SIDE.dp))
            (page.entry as? MomentEntry.Recorded)?.let { DeleteMoment(it.deletion, saving, actions::deleteMoment) }
        }
    }
}

/** "Delete moment", destructive, then "Delete from the timeline?" with what goes; Cancel, Back or outside keep it. */
@Composable
private fun DeleteMoment(
    prompt: EntryDeletionPrompt,
    saving: Boolean,
    onDelete: () -> Unit,
) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { isAsking = true }, enabled = !saving) {
        Text(Strings.deleteMoment.text(), color = MaterialTheme.colorScheme.error)
    }
    if (isAsking) {
        AlertDialog(
            onDismissRequest = { isAsking = false },
            title = { Text(prompt.title.text()) },
            text = { Text(prompt.message.text()) },
            confirmButton = {
                TextButton(onClick = {
                    isAsking = false
                    onDelete()
                }) { Text(Strings.delete.text(), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { isAsking = false }) { Text(Strings.cancel.text()) } },
        )
    }
}

private const val PROGRESS_SIDE = 24
