package app.dadsaga.presentation.hero

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.LookMenuRows
import app.dadsaga.presentation.shared.LookRow
import app.dadsaga.presentation.shared.text

/**
 * "Your look" (iOS's `looksSection`, ADR-0108 §5): a heading and a card of four rows, each opening a Material menu of
 * its part's options. The names are the content's, in the language shown.
 */
@Composable
internal fun LooksSection(
    looks: List<LookRow>,
    onSelect: (part: String, option: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        Text(
            Strings.yourLook.text(),
            Modifier.semantics { heading() },
            style = DSFont.headline.style,
            color = DSColor.textPrimary,
        )
        LookMenuRows(looks, onSelect, Modifier.clip(DSShape.card).background(DSColor.surface))
    }
}
