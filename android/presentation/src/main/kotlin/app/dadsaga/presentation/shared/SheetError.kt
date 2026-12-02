package app.dadsaga.presentation.shared

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.style

/**
 * Why a save failed, beside the button that saves (iOS's `SheetError`, ADR-0097 §8): in the caption font and the boss
 * tint, centred. A polite live region, so TalkBack reads it out as it appears: the dad may not be looking at it. The
 * region stays composed without a [message], empty, as wide as its place and one dp high: a node of no size isn't
 * given to TalkBack at all, and the error would arrive as a node that appears rather than as a change of its text,
 * which TalkBack reads.
 */
@Composable
fun SheetError(
    message: String?,
    modifier: Modifier = Modifier,
) {
    Text(
        message.orEmpty(),
        modifier
            .fillMaxWidth()
            .then(if (message == null) Modifier.height(1.dp) else Modifier)
            .semantics { liveRegion = LiveRegionMode.Polite },
        style = DSFont.caption.style,
        color = DSColor.boss,
        textAlign = TextAlign.Center,
    )
}
