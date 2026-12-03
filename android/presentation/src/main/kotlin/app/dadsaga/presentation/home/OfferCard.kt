package app.dadsaga.presentation.home

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.AdaptiveStack
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.IconLabel
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.text

/**
 * The calm card for a new title (iOS's `OfferCard` with a `TitleCard`, ADR-0055 §6, ADR-0100 §6): "You became “Steady
 * hands”." beside the laurel, "Level 4", "You got: Changing bag.", then "Nice". No confetti, no haptic, nothing about
 * the next title. Its texts are one TalkBack node; the button is its own. It grows from 0.95 the first time it shows;
 * the list's item fades it in and out.
 */
@Composable
internal fun OfferCard(
    card: TitleCard,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Saved with the list's item, so scrolling it away and back doesn't grow it again; a later title's card grows.
    var grown by rememberSaveable(card.titleID) { mutableStateOf(false) }
    val scale = remember(card.titleID) { Animatable(if (grown) 1f else GROW_FROM) }
    LaunchedEffect(scale) {
        grown = true
        scale.animateTo(1f, iosSpring(GROW_RESPONSE, GROW_DAMPING))
    }
    Column(
        modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }.fillMaxWidth()
            .background(DSColor.surface, DSShape.card)
            .padding(DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
        ) {
            IconLabel(
                card.title.text(),
                painterResource(R.drawable.symbol_workspace_premium_fill),
                DSColor.textPrimary,
                font = DSFont.headline,
            )
            Text(card.level.text(), style = DSFont.subheadline.style, color = DSColor.textPrimary)
            card.message?.let {
                Text(it.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary)
            }
        }
        // iOS's `.glassProminent` in an AdaptiveStack, ready for a decline button (3.1b, 4.4b).
        AdaptiveStack(DSSpacing.s.dp, Modifier.padding(top = DSSpacing.xs.dp)) {
            Button(onClick = onClose) { Text(Strings.nice.text(), style = DSFont.subheadline.style) }
        }
    }
}

private const val GROW_FROM = 0.95f
private const val GROW_RESPONSE = 0.35
private const val GROW_DAMPING = 0.85f
