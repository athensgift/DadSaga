package app.dadsaga.presentation.shared

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.R
import app.dadsaga.designsystem.R as DesignSystemR

/**
 * A row that opens a Material menu of its options (ADR-0108 §5, ADR-0109 §5): the look's parts, the language and the
 * appearance. Its title at the start, the chosen option and the menu's symbol at the end, the rows' values sharing one
 * edge as iOS's. One node for TalkBack, a dropdown list named by the title with the option as its state ("Beard,
 * Full"), collapsed or expanded; the menu's items are radio buttons. [icon], when given, is Settings' symbol at the
 * start, which TalkBack skips. Each text keeps to one line while it fits and wraps by words rather than clipping at
 * the largest sizes; the menu opens from the value.
 */
@Composable
fun MenuRow(
    title: LocalizedText,
    options: List<MenuOption>,
    selectedID: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
) {
    var isOpen by remember { mutableStateOf(false) }
    val titleText = title.text()
    val chosen =
        options
            .firstOrNull { it.id == selectedID }
            ?.title
            ?.text()
            .orEmpty()
    BoxWithConstraints(modifier) {
        // The value keeps its words whole: it may take up to this share of the row, and the title wraps by words.
        val valueWidth = maxWidth * VALUE_SHARE
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { isOpen = true }
                .menuRowSemantics(titleText, chosen, isOpen) { isOpen = it }
                .heightIn(min = scaled(MENU_ROW_MINIMUM_HEIGHT, DSFont.body))
                .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
            horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                RowIcon(icon)
                // Settings' other rows put a wider gap after their symbol: the titles start on one edge.
                Spacer(Modifier.width((DSSpacing.m - DSSpacing.s).dp))
            }
            Text(titleText, Modifier.weight(1f), style = DSFont.body.style, color = DSColor.textPrimary)
            // The menu opens from the value, where it was tapped, not from the row's start.
            Box(Modifier.widthIn(max = valueWidth)) {
                Row(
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
                OptionsMenu(options, selectedID, isOpen, onClose = { isOpen = false }, onSelect = onSelect)
            }
        }
    }
}

/** The most of the row the chosen option takes before it wraps. */
private const val VALUE_SHARE = 0.6f

/** One node: the title, the option chosen as its state, and whether its menu is open. */
private fun Modifier.menuRowSemantics(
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

/** The options, the chosen one marked; each a radio button for TalkBack. */
@Composable
private fun OptionsMenu(
    options: List<MenuOption>,
    selectedID: String,
    isOpen: Boolean,
    onClose: () -> Unit,
    onSelect: (String) -> Unit,
) {
    DropdownMenu(expanded = isOpen, onDismissRequest = onClose) {
        options.forEach { option ->
            val isSelected = option.id == selectedID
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
private const val MENU_ROW_MINIMUM_HEIGHT = 52

/** A Settings row's symbol at its start, as large as the body's line, in the accent; TalkBack skips it. */
@Composable
fun RowIcon(
    @DrawableRes icon: Int,
    tint: Color = DSColor.accent,
) {
    Icon(
        painterResource(icon),
        contentDescription = null,
        modifier = Modifier.size(DSFont.body.lineHeight()),
        tint = tint,
    )
}
