package app.dadsaga.presentation.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.AdaptiveStack
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSHeroInk
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.text
import app.dadsaga.designsystem.R as DesignR

/**
 * "Saved · Undo" under home's list, in its own room (iOS's `UndoBar`, ADR-0100 §6, ADR-0059 §3): it slides up with a
 * fade on iOS's spring while [offer] is set. No count and no timer on screen (ADR-0006): the view model ends the offer.
 * "Couldn't undo. Please try again." is a polite live region, which TalkBack reads as it comes.
 */
@Composable
internal fun UndoBar(
    offer: UndoOffer?,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The last one shown, so the bar leaves with its own message.
    var shown by remember { mutableStateOf(offer) }
    if (offer != null) shown = offer
    AnimatedVisibility(
        visible = offer != null,
        modifier = modifier,
        enter =
            slideInVertically(iosSpring<IntOffset>(BAR_RESPONSE, BAR_DAMPING)) { it } +
                fadeIn(iosSpring(BAR_RESPONSE, BAR_DAMPING)),
        exit =
            slideOutVertically(iosSpring<IntOffset>(BAR_RESPONSE, BAR_DAMPING)) { it } +
                fadeOut(iosSpring(BAR_RESPONSE, BAR_DAMPING)),
    ) {
        shown?.let { Bar(it, onUndo) }
    }
}

@Composable
private fun Bar(
    offer: UndoOffer,
    onUndo: () -> Unit,
) {
    AdaptiveStack(
        DSSpacing.m.dp,
        Modifier
            .padding(start = DSSpacing.m.dp, end = DSSpacing.m.dp, bottom = DSSpacing.s.dp)
            .widthIn(max = ReadableWidth)
            .fillMaxWidth()
            .floatingShadow(DSShape.card, DSColor.pair(DSHeroInk.ink))
            .background(DSColor.surface, DSShape.card)
            .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
    ) {
        Message(offer.didFail, Modifier.fillRest())
        TextButton(onClick = onUndo, colors = ButtonDefaults.textButtonColors(contentColor = DSColor.accent)) {
            val font = DSFont.headline
            Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    painterResource(R.drawable.symbol_undo),
                    contentDescription = null,
                    modifier = Modifier.size(font.lineHeight()),
                )
                Text(Strings.undo.text(), style = font.style)
            }
        }
    }
}

/** "Saved" with a check in the XP tint, or "Couldn't undo…" with a mark in the boss tint; the text in the primary. */
@Composable
private fun Message(
    didFail: Boolean,
    modifier: Modifier,
) {
    val font = DSFont.subheadline
    Row(
        modifier.semantics(mergeDescendants = true) { if (didFail) liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            painterResource(if (didFail) R.drawable.symbol_error_fill else DesignR.drawable.symbol_check_circle_fill),
            contentDescription = null,
            modifier = Modifier.size(font.lineHeight()),
            tint = if (didFail) DSColor.boss else DSColor.xp,
        )
        Text(
            (if (didFail) Strings.undoFailed else Strings.saved).text(),
            style = font.style,
            color = DSColor.textPrimary,
        )
    }
}

private const val BAR_RESPONSE = 0.35
private const val BAR_DAMPING = 0.8f
