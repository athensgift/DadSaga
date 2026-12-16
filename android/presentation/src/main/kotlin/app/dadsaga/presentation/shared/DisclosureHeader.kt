package app.dadsaga.presentation.shared

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFontSpec
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.designsystem.R as DesignSystemR

/**
 * The row that opens and closes what is under it, iOS's `DisclosureGroup` label: its title and a chevron, on the whole
 * width. TalkBack hears one node with the action that matches, expand or collapse, and says the state itself.
 */
@Composable
internal fun DisclosureHeader(
    title: LocalizedText,
    isOpen: Boolean,
    onChange: (Boolean) -> Unit,
    font: DSFontSpec,
) {
    val turn by animateFloatAsState(if (isOpen) QUARTER_TURN else 0f, label = "chevron")
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = MINIMUM_HEIGHT.dp)
            .clickable(role = Role.Button) { onChange(!isOpen) }
            .semantics(mergeDescendants = true) {
                if (isOpen) {
                    collapse {
                        onChange(false)
                        true
                    }
                } else {
                    expand {
                        onChange(true)
                        true
                    }
                }
            }.padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title.text(), Modifier.weight(1f), style = font.style, color = DSColor.textPrimary)
        Icon(
            painterResource(DesignSystemR.drawable.symbol_chevron_right),
            contentDescription = null,
            modifier = Modifier.rotate(turn),
            tint = DSColor.textSecondary,
        )
    }
}

/** iOS's row is at least 50 pt high. */
private const val MINIMUM_HEIGHT = 50

/** The chevron points at what is under the row while it shows. */
private const val QUARTER_TURN = 90f
