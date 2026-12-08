package app.dadsaga.presentation.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.HeroAvatar
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.designsystem.R as DesignSystemR

/**
 * The heroes to choose from (iOS's `HeroPicker`, ADR-0097 §8, ADR-0108 §5), each drawn with the dad's skin tone and,
 * given [features], his look (onboarding draws the standard one): as many columns as fit cards of 150 dp, grown with
 * the headline font, so large text gets one hero per row rather than names broken mid-word. A short last row keeps
 * its columns' width; each row is as tall as its tallest card. Not lazy: six heroes, in a scrolling column. Every
 * hero is equally strong (ADR-0006).
 */
@Composable
fun HeroPicker(
    heroes: List<HeroOption>,
    skin: AvatarSkin,
    selectedHeroID: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    features: HeroFeatures? = null,
) {
    val minimum = maxOf(HERO_CARD_MINIMUM.dp, scaled(HERO_CARD_MINIMUM, DSFont.headline))
    val spacing = DSSpacing.m.dp
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = gridColumns(maxWidth, minimum, spacing)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(spacing)) {
            heroes.chunked(columns).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    row.forEach { hero ->
                        HeroOptionCard(
                            hero,
                            skin,
                            features,
                            isSelected = hero.id == selectedHeroID,
                            onSelect = { onSelect(hero.id) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** How many cards at least [minimum] wide fit in [width], [spacing] apart: at least one. The wardrobe's grid too. */
internal fun gridColumns(
    width: Dp,
    minimum: Dp,
    spacing: Dp,
): Int = maxOf(1, ((width + spacing) / (minimum + spacing)).toInt())

/**
 * One hero, a radio button named by his title and tagline: his figure, which cheers on being chosen and which TalkBack
 * skips; once chosen, a border in his colour and a check in the accent (his gold and teal are below 3:1 on the card,
 * ADR-0033).
 */
@Composable
private fun HeroOptionCard(
    hero: HeroOption,
    skin: AvatarSkin,
    features: HeroFeatures?,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clip(DSShape.card)
            .background(DSColor.surface)
            .border(
                SELECTED_BORDER.dp,
                if (isSelected) DSColor.pair(hero.style.tintInk.pair) else Color.Transparent,
                DSShape.card,
            ).selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(DSSpacing.m.dp),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HeroAvatar(
                hero.style,
                size = AVATAR_SIZE.dp,
                skin = skin,
                features = features,
                cheerTrigger = if (isSelected) 1 else 0,
            )
            Text(
                hero.title.text(),
                style = DSFont.headline.style,
                color = DSColor.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                hero.tagline.text(),
                style = DSFont.caption.style,
                color = DSColor.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
        // Above the figure, which cheers when tapped and would take the tap from the card (iOS's
        // `allowsHitTesting(false)`): it takes no event itself, so the card's own selection gets each one.
        Box(
            Modifier.matchParentSize().pointerInput(
                Unit,
            ) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
        )
        if (isSelected) {
            Icon(
                painterResource(DesignSystemR.drawable.symbol_check_circle_fill),
                contentDescription = null,
                modifier = Modifier.align(Alignment.TopEnd).padding(DSSpacing.s.dp).size(DSFont.symbol.lineHeight()),
                tint = DSColor.accent,
            )
        }
    }
}

/** iOS's card minimum, which the 120 dp figure needs. */
private const val HERO_CARD_MINIMUM = 150
private const val AVATAR_SIZE = 120
private const val SELECTED_BORDER = 2.5f
