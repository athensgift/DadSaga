package app.dadsaga.presentation.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings

/**
 * The skin tone's name with its swatches (iOS's `SkinToneRow`, ADR-0097 §7): beside them while the name fits on the
 * line, above them otherwise, as `ViewThatFits` chooses on iOS.
 */
@Composable
fun SkinToneRow(
    label: String,
    selection: AvatarSkin,
    onSelect: (AvatarSkin) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = DSFont.body.style, color = DSColor.textPrimary)
        SkinTonePicker(selection, onSelect)
    }
}

/**
 * Five swatches, one per tone, as radio buttons in a group, each named for its tone: a 26 dp circle in the tone's
 * colour with a hairline that keeps the lightest apart from the card, inside a 48 dp target; the chosen one ringed in
 * the accent.
 */
@Composable
fun SkinTonePicker(
    selection: AvatarSkin,
    onSelect: (AvatarSkin) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.selectableGroup()) {
        AvatarSkin.entries.forEach { skin ->
            val isSelected = skin == selection
            val name = skin.title.text()
            Box(
                Modifier
                    .size(TARGET.dp)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(skin) })
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size((SWATCH + 2 * DSSpacing.xxs).dp)
                        .border(RING.dp, if (isSelected) DSColor.accent else Color.Transparent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(SWATCH.dp)
                            .background(DSColor.pair(skin.basePair), CircleShape)
                            .border(1.dp, DSColor.textPrimary.copy(alpha = HAIRLINE_OPACITY), CircleShape),
                    )
                }
            }
        }
    }
}

/** The tone's name, which TalkBack reads for its swatch. */
val AvatarSkin.title: LocalizedText
    get() =
        when (this) {
            AvatarSkin.LIGHT -> Strings.light
            AvatarSkin.MEDIUM_LIGHT -> Strings.mediumLight
            AvatarSkin.MEDIUM -> Strings.medium
            AvatarSkin.MEDIUM_DARK -> Strings.mediumDark
            AvatarSkin.DARK -> Strings.dark
        }

// iOS's SkinTonePicker, with Android's 48 dp touch target.
private const val TARGET = 48
private const val SWATCH = 26
private const val RING = 2.5f
private const val HAIRLINE_OPACITY = 0.12f
