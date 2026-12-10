package app.dadsaga.presentation.shared

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSDivider
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText

// The sections and rows Settings' list and the weekly reminder's page share (ADR-0109 §6, ADR-0111 §8).

/** A section: its heading (none for Start over), its card of rows, and a footer in secondary text under it. */
@Composable
internal fun SettingsSection(
    title: LocalizedText?,
    footer: LocalizedText? = null,
    isError: Boolean = false,
    rows: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        if (title != null) {
            Text(
                title.text(),
                Modifier.padding(start = DSSpacing.m.dp).semantics { heading() },
                style = DSFont.subheadline.style,
                color = DSColor.textSecondary,
            )
        }
        Column(Modifier.fillMaxWidth().clip(DSShape.card).background(DSColor.surface), content = rows)
        if (footer != null) {
            Text(
                footer.text(),
                Modifier
                    .padding(horizontal = DSSpacing.m.dp)
                    .semantics { if (isError) liveRegion = LiveRegionMode.Polite },
                style = DSFont.caption.style,
                color = if (isError) MaterialTheme.colorScheme.error else DSColor.textSecondary,
            )
        }
    }
}

/** The line between a card's rows, inset at the start. */
@Composable
internal fun RowDivider() {
    DSDivider(Modifier.padding(start = DSSpacing.m.dp))
}

/** A switch on the row's whole width, one node for TalkBack; [icon], when given, is Settings' symbol at the start. */
@Composable
internal fun SwitchRow(
    title: LocalizedText,
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
    @DrawableRes icon: Int? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = isOn, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = scaled(SETTINGS_ROW_MINIMUM_HEIGHT, DSFont.body))
            .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) RowIcon(icon)
        Text(title.text(), Modifier.weight(1f), style = DSFont.body.style, color = DSColor.textPrimary)
        Switch(checked = isOn, onCheckedChange = null)
    }
}

/** iOS's `.frame(minHeight: 52)`, grown with the text. */
internal const val SETTINGS_ROW_MINIMUM_HEIGHT = 52
