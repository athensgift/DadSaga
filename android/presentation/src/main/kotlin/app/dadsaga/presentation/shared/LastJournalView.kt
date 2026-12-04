package app.dadsaga.presentation.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings

/** iOS's `DSColor.legendary.opacity(0.1)` behind the last journal. */
private const val LAST_JOURNAL_FILL_OPACITY = 0.1f

/**
 * "Last time (Nov 3) you wrote:" and what he wrote, with the photos' cover, on a quest or boss sheet (ADR-0103 §9). One
 * TalkBack node: the title and note, how many photos, and "Show photos" when there are some. A tap on the cover opens
 * them.
 *
 * @param onOpen the photos' stored ids and the page to start at.
 */
@Composable
internal fun LastJournalView(
    last: LastJournal,
    loader: PhotoLoader,
    onOpen: (PhotoViewerRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val open = { onOpen(PhotoViewerRequest(last.photoIDs, 0)) }
    val count = photoCountText(last.photoIDs.size)?.text()
    val showPhotos = Strings.showPhotos.text()
    Row(
        modifier
            .fillMaxWidth()
            .background(DSColor.legendary.copy(alpha = LAST_JOURNAL_FILL_OPACITY), DSShape.card)
            .padding(DSSpacing.m.dp)
            .semantics(mergeDescendants = true) {
                count?.let { stateDescription = it }
                if (last.photoIDs.isNotEmpty()) {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(showPhotos) {
                                open()
                                true
                            },
                        )
                }
            },
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (last.photoIDs.isNotEmpty()) {
            // Hidden from TalkBack, whose "Show photos" opens them: a tap gesture, not a clickable node.
            PhotoThumbnail(
                last.photoIDs,
                loader,
                Modifier.clearAndSetSemantics {}.pointerInput(last.photoIDs) { detectTapGestures { open() } },
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp)) {
            Text(last.title.text(), style = DSFont.caption.style, color = DSColor.textSecondary)
            last.note?.let {
                Text(it, style = DSFont.body.style.copy(fontStyle = FontStyle.Italic), color = DSColor.textPrimary)
            }
        }
    }
}
