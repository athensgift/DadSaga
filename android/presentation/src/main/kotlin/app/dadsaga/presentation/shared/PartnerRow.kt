package app.dadsaga.presentation.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings

/**
 * "I have a partner", with the line under it (iOS's `PartnerRow`, ADR-0053 §4, ADR-0097 §7): a card that is one
 * toggleable node with the switch role. On by default; nothing asks why.
 */
@Composable
fun PartnerRow(
    hasPartner: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(DSShape.card)
            .background(DSColor.surface)
            .notForAutofill()
            .toggleable(value = hasPartner, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = ROW_MINIMUM_HEIGHT.dp)
            .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xxs.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                Strings.iHaveAPartner.text(),
                Modifier.weight(1f).padding(end = DSSpacing.s.dp),
                style = DSFont.body.style,
                color = DSColor.textPrimary,
            )
            Switch(checked = hasPartner, onCheckedChange = null)
        }
        Text(Strings.partnerCardsExplainer.text(), style = DSFont.caption.style, color = DSColor.textSecondary)
    }
}

/** iOS's `.frame(minHeight: 50)` for a form's row. */
internal const val ROW_MINIMUM_HEIGHT = 50
