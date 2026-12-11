package app.dadsaga.presentation.home

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import app.dadsaga.localization.LocalizedText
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
    OfferCardFrame(
        title = card.title,
        icon = R.drawable.symbol_workspace_premium_fill,
        detail = card.level,
        message = card.message,
        modifier =
            modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
    ) {
        Button(onClick = onClose) { Text(Strings.nice.text(), style = DSFont.subheadline.style) }
    }
}

/**
 * The weekly reminder's offer (iOS's `OfferCard` with a `ReminderOffer`, ADR-0024 §3, ADR-0111 §8): what it would be,
 * then "Yes, send it" and "No, thanks". Either hides it for good.
 */
@Composable
internal fun OfferCard(
    offer: ReminderOffer,
    onAnswer: (accept: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    OfferCardFrame(
        title = Strings.aReminderOnceAWeek,
        icon = R.drawable.symbol_notifications,
        detail = null,
        message = offer.message,
        modifier = modifier,
    ) {
        Button(onClick = { onAnswer(true) }) { Text(Strings.yesSendIt.text(), style = DSFont.subheadline.style) }
        TextButton(onClick = { onAnswer(false) }) { Text(Strings.noThanks.text(), style = DSFont.subheadline.style) }
    }
}

/**
 * The film's offer (iOS's `OfferCard` with a `SagaFilmOffer`, ADR-0037 §5, ADR-0123 §9): "A short film?", whose film
 * and of what, where it is made, then "Make the film" and "Not now". Either hides it for good; nothing about time.
 */
@Composable
internal fun OfferCard(
    offer: SagaFilmOffer,
    onAnswer: (accept: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    OfferCardFrame(
        title = offer.title,
        icon = R.drawable.symbol_movie,
        detail = offer.childLine,
        message = offer.message,
        modifier = modifier,
    ) {
        Button(onClick = { onAnswer(true) }) { Text(offer.accept.text(), style = DSFont.subheadline.style) }
        TextButton(onClick = { onAnswer(false) }) { Text(offer.decline.text(), style = DSFont.subheadline.style) }
    }
}

/** What every offer's card shares: its texts, one TalkBack node, then its buttons, each its own. */
@Suppress("LongParameterList") // The card's three texts, its symbol, the modifier and the buttons.
@Composable
private fun OfferCardFrame(
    title: LocalizedText,
    @DrawableRes icon: Int,
    detail: LocalizedText?,
    message: LocalizedText?,
    modifier: Modifier,
    buttons: @Composable () -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(DSColor.surface, DSShape.card)
            .padding(DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
        ) {
            IconLabel(title.text(), painterResource(icon), DSColor.textPrimary, font = DSFont.headline)
            detail?.let { Text(it.text(), style = DSFont.subheadline.style, color = DSColor.textPrimary) }
            message?.let { Text(it.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary) }
        }
        AdaptiveStack(DSSpacing.s.dp, Modifier.padding(top = DSSpacing.xs.dp)) { buttons() }
    }
}

private const val GROW_FROM = 0.95f
private const val GROW_RESPONSE = 0.35
private const val GROW_DAMPING = 0.85f
