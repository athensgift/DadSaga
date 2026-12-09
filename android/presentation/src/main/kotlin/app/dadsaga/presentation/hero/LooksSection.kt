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
                LookMenuRow(row) { option -> onSelect(row.part, option) }
            }
        }
    }
}

/**
 * One part: its name at the start, the chosen option and the menu's symbol at the end, the rows' values sharing one
 * edge as iOS's. One node for TalkBack, a dropdown list named by the part with the option as its state ("Beard,
 * Full"), collapsed or expanded; the menu's items are radio buttons. Each text keeps to one line while it fits and
 * wraps to more rather than clipping at the largest sizes.
 */
@Composable
private fun LookMenuRow(
    row: LookRow,
    onSelect: (String) -> Unit,
) {
    var isOpen by remember { mutableStateOf(false) }
    val title = row.title.text()
    val chosen =
        row.options
            .firstOrNull { it.id == row.selectedID }
            ?.title
            ?.text()
            .orEmpty()
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { isOpen = true }
                .lookRowSemantics(title, chosen, isOpen) { isOpen = it }
                .heightIn(min = scaled(ROW_MINIMUM_HEIGHT, DSFont.body))
                .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
            horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.weight(1f), style = DSFont.body.style, color = DSColor.textPrimary)
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    chosen,
                    Modifier.weight(1f, fill = false),
                    style = DSFont.body.style,
                    color = DSColor.accent,
                    textAlign = TextAlign.End,
                )
                Icon(
                    painterResource(R.drawable.symbol_unfold_more),
                    contentDescription = null,
                    modifier = Modifier.size(DSFont.caption.lineHeight()),
                    tint = DSColor.accent,
                )
            }
        }
        OptionsMenu(row, isOpen, onClose = { isOpen = false }, onSelect = onSelect)
    }
}

/** One node: the part's name, the option chosen as its state, and whether its menu is open. */
private fun Modifier.lookRowSemantics(
    title: String,
    chosen: String,
    isOpen: Boolean,
    setOpen: (Boolean) -> Unit,
): Modifier =
    clearAndSetSemantics {
        role = Role.DropdownList
        contentDescription = title
        stateDescription = chosen
        onClick {
            setOpen(true)
            true
        }
        // TalkBack says "collapsed" or "expanded" from the action the row offers.
        if (isOpen) {
            collapse {
                setOpen(false)
                true
            }
        } else {
            expand {
                setOpen(true)
                true
            }
        }
    }

/** The part's options, the chosen one marked; each a radio button for TalkBack. */
@Composable
private fun OptionsMenu(
    row: LookRow,
    isOpen: Boolean,
    onClose: () -> Unit,
    onSelect: (String) -> Unit,
) {
    DropdownMenu(expanded = isOpen, onDismissRequest = onClose) {
        row.options.forEach { option ->
            val isSelected = option.id == row.selectedID
            DropdownMenuItem(
                text = { Text(option.title.text(), style = DSFont.body.style) },
                onClick = {
                    onClose()
                    onSelect(option.id)
                },
                modifier =
                    Modifier.semantics {
                        role = Role.RadioButton
                        selected = isSelected
                    },
                trailingIcon =
                    if (isSelected) {
                        {
                            Icon(
                                painterResource(DesignSystemR.drawable.symbol_check_circle_fill),
                                contentDescription = null,
                                tint = DSColor.accent,
                            )
                        }
                    } else {
                        null
                    },
            )
        }
    }
}

/** iOS's `.frame(minHeight: 52)`, grown with the text. */
private const val ROW_MINIMUM_HEIGHT = 52
