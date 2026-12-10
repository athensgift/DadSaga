package app.dadsaga.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * The app's main call to action: full width, filled with the accent (iOS's `PrimaryButton`). Material's button gives
 * the label `onTint` while enabled and the system's disabled colours when not, and a touch target of at least 48 dp.
 */
@Composable
fun PrimaryButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = DSSpacing.l.dp, vertical = DSSpacing.m.dp),
    ) {
        Text(title, style = DSFont.headline.style, textAlign = TextAlign.Center)
    }
}

/** A quest's or a boss fight's look on a [QuestCard]. */
enum class QuestCardStyle {
    QUEST,
    BOSS,
    ;

    /** The tile's fill and the badge's and hint's colour. */
    val tint: Color
        @Composable
        @ReadOnlyComposable
        get() =
            when (this) {
                QUEST -> DSColor.accent
                BOSS -> DSColor.boss
            }
}

/**
 * A row for a quest, boss fight or legendary moment: icon tile, text, and a badge (iOS's `QuestCard`). TalkBack reads
 * it as one node; with [onClick] it is a button, its ripple kept to the card's corners.
 *
 * [folded] draws iOS's `DoneCardRow` instead (ADR-0102 §2): a card the dad has done as one row, its icon, title, badge
 * and [footnote], with a chevron that marks it opens, except at the accessibility text sizes, where it would stand
 * alone on a line. Both are drawn by this one composable, so the row and the whole card are one node: TalkBack's focus
 * stays on it as it opens (ADR-0102 §5). The caller animates the change.
 *
 * @param icon the tile's symbol, also drawn beside [skill]: a drawable, not a [Painter], since a painter holds its own
 *   drawing and two places drawing one at two sizes overwrite each other's (a small copy on the tile).
 * @param footnote an optional "done" line under the text, e.g. how many times a quest was completed.
 * @param hint an optional marker that there is more inside, e.g. the title of a tip.
 * @param skill the skill the card feeds, shown with the icon, e.g. "Care".
 */
@Suppress("LongParameterList") // iOS's QuestCard, parameter for parameter (ADR-0092 §4).
@Composable
fun QuestCard(
    title: String,
    subtitle: String,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    badge: String? = null,
    style: QuestCardStyle = QuestCardStyle.QUEST,
    footnote: String? = null,
    hint: String? = null,
    skill: String? = null,
    folded: Boolean = false,
) {
    val card = modifier.fillMaxWidth().clip(DSShape.card).background(DSColor.surface)
    val node =
        if (onClick != null) {
            card.clickable(role = Role.Button, onClick = onClick)
        } else {
            card.semantics(mergeDescendants = true) {}
        }
    // One node for both forms, so TalkBack's focus and the caller's size animation stay as it opens (ADR-0102 §5).
    Box(node) {
        if (folded) {
            FoldedCard(title, icon, style.tint, badge, footnote)
        } else {
            WholeCard(title, subtitle, icon, style.tint, badge, footnote, hint, skill)
        }
    }
}

/** iOS's `DoneCardRow`'s content: icon, title, badge and done line, and the chevron below the accessibility sizes. */
@Composable
private fun FoldedCard(
    title: String,
    @DrawableRes icon: Int,
    tint: Color,
    badge: String?,
    doneLine: String?,
) {
    val row = Modifier.fillMaxWidth().padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp)
    AdaptiveStack(DSSpacing.m.dp, row) {
        IconTile(painterResource(icon), tint)
        Column(Modifier.fillRest(), verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp)) {
            CardTitle(title, tint, badge = badge)
            doneLine?.let { IconLabel(it, painterResource(R.drawable.symbol_check_circle_fill), DSColor.xp) }
        }
        // Stacked at the accessibility sizes, it would stand alone on a line.
        if (!isAccessibilityTextSize()) {
            Icon(
                painterResource(R.drawable.symbol_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(DSFont.caption.lineHeight()).rotate(QUARTER_TURN).testTag(CHEVRON_TAG),
                tint = DSColor.textSecondary,
            )
        }
    }
}

@Suppress("LongParameterList") // QuestCard's lines, passed on.
@Composable
private fun WholeCard(
    title: String,
    subtitle: String,
    @DrawableRes icon: Int,
    tint: Color,
    badge: String?,
    footnote: String?,
    hint: String?,
    skill: String?,
) {
    AdaptiveStack(DSSpacing.m.dp, Modifier.fillMaxWidth().padding(DSSpacing.m.dp), verticalAlignment = Alignment.Top) {
        IconTile(painterResource(icon), tint)
        Column(Modifier.fillRest(), verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp)) {
            CardTitle(title, tint, badge = badge)
            Text(subtitle, style = DSFont.subheadline.style, color = DSColor.textSecondary)
            val line = Modifier.padding(top = DSSpacing.xs.dp)
            skill?.let { IconLabel(it, painterResource(icon), DSColor.textSecondary, line) }
            hint?.let { IconLabel(it, painterResource(R.drawable.symbol_lightbulb_fill), tint, line) }
            footnote?.let { IconLabel(it, painterResource(R.drawable.symbol_check_circle_fill), DSColor.xp, line) }
        }
    }
}

/** The folded card's chevron, for the device tests. */
internal const val CHEVRON_TAG = "foldedCardChevron"

/**
 * iOS's `Label`: an icon as tall as the text's line, then the text, the icon on the first line when the text wraps
 * (ADR-0092 §4). Public since home's title line and empty firsts use it (ADR-0098), in [font]; [textAlign] lines up
 * wrapped text, as iOS's `multilineTextAlignment`. The icon is decorative. Give it a painter of its own: one drawn at
 * two sizes keeps only one cached drawing (ADR-0092 §5).
 */
@Composable
fun IconLabel(
    text: String,
    icon: Painter,
    color: Color,
    modifier: Modifier = Modifier,
    font: DSFontSpec = DSFont.caption,
    textAlign: TextAlign? = null,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(font.lineHeight()), tint = color)
        Text(text, style = font.style, color = color, textAlign = textAlign)
    }
}

/**
 * A card's symbol on a tinted square, growing as body text grows so the symbol stays inside it (iOS's `IconTile`).
 * Decorative: no TalkBack node, since the card's text says the same. Filled flat, without iOS's gradient (ADR-0092 §4).
 * Give it a painter of its own: one drawn at two sizes keeps only one cached drawing (ADR-0092 §5).
 */
@Composable
fun IconTile(
    icon: Painter,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.size(scaled(ICON_TILE_SIZE, DSFont.body)).background(tint, DSShape.tile),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(DSFont.tileSymbol.lineHeight()),
            tint = DSColor.onTint,
        )
    }
}

/** The line between two rows, the only one a screen draws: detekt refuses Material's (ADR-0117). */
@Composable
fun DSDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(DSColor.divider))
}

/** The right chevron turned to point down, iOS's `chevron.down`. */
private const val QUARTER_TURN = 90f

/** `Components.swift`'s `@ScaledMetric(relativeTo: .body)` tile, in dp at the default font size (ADR-0092 §4). */
internal const val ICON_TILE_SIZE = 36
