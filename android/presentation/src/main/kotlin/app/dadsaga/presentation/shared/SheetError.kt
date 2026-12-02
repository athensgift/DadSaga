package app.dadsaga.presentation.shared

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.style

/**
 * Why a save failed, beside the button that saves (iOS's `SheetError`, ADR-0097 §8): in the caption font and the boss
 * tint, centred. A polite live region, so TalkBack reads it out as it appears: the dad may not be looking at it.
 * Nothing is drawn without a [message].
 */
@Composable
fun SheetError(
    message: String?,
    modifier: Modifier = Modifier,
) {
    if (message == null) return
    Text(
        message,
        modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = DSFont.caption.style,
        color = DSColor.boss,
        textAlign = TextAlign.Center,
    )
}
