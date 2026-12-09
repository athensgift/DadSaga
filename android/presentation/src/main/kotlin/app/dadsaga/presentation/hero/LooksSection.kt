package app.dadsaga.presentation.hero

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.MenuRow
import app.dadsaga.presentation.shared.text
import app.dadsaga.designsystem.R as DesignSystemR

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
        Column(Modifier.fillMaxWidth().clip(DSShape.card).background(DSColor.surface)) {
            looks.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(Modifier.padding(start = DSSpacing.m.dp))
                MenuRow(
                    title = row.title,
                    options = row.options,
                    selectedID = row.selectedID,
                    onSelect = { option -> onSelect(row.part, option) },
                )
            }
        }
    }
}
