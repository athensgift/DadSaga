package app.dadsaga.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.AdaptiveStack
import app.dadsaga.designsystem.CardTitle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSRadius
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.IconLabel
import app.dadsaga.designsystem.IconTile
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.text

/**
 * The selected child's legendary moments (iOS's `MomentsSectionView`, ADR-0098 §7): the heading with how many are
 * captured, no total (ADR-0020 §4), then a gold card per first, newest first, or the empty prompt. Read-only until
 * 2.6d adds the "+", the prompt's tap and the cards' pages.
 */
internal fun LazyListScope.momentsItems(
    moments: Moments,
    itemModifier: Modifier,
) {
    item(key = "moments") { MomentsHeader(moments, itemModifier.padding(top = DSSpacing.l.dp)) }
    if (moments.cards.isEmpty()) {
        item(key = "moments-empty") { EmptyMoments(moments, itemModifier) }
    }
    items(moments.cards, key = { "moment-${it.id}" }) { card ->
        MomentCard(card, itemModifier.padding(bottom = DSSpacing.s.dp))
    }
}

@Composable
private fun MomentsHeader(
    moments: Moments,
    modifier: Modifier,
) {
    Row(
        modifier.padding(bottom = DSSpacing.s.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
    ) {
        Text(
            Strings.legendaryMoments.text(),
            Modifier.alignByBaseline().semantics { heading() },
            style = DSFont.title.style,
            color = DSColor.textPrimary,
        )
        Text(
            moments.count.toString(),
            Modifier.alignByBaseline(),
            style = DSFont.caption.style,
            color = DSColor.legendary,
        )
    }
}

/** "Capture the first one…" in a dashed gold outline. */
@Composable
private fun EmptyMoments(
    moments: Moments,
    modifier: Modifier,
) {
    val outline = DSColor.legendary.copy(alpha = OUTLINE_OPACITY)
    IconLabel(
        moments.emptyText.text(),
        painterResource(R.drawable.symbol_auto_awesome_fill),
        DSColor.textSecondary,
        modifier
            .fillMaxWidth()
            .drawBehind {
                val width = OUTLINE_WIDTH.dp.toPx()
                drawRoundRect(
                    outline,
                    topLeft =
                        Offset(width / 2, width / 2),
                    size =
                        Size(size.width - width, size.height - width),
                    cornerRadius = CornerRadius(DSRadius.card.dp.toPx()),
                    style =
                        Stroke(
                            width,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH.dp.toPx(), GAP.dp.toPx())),
                        ),
                )
            }.padding(DSSpacing.m.dp),
        font = DSFont.subheadline,
    )
}

/** A captured first as a gold card: a star, "👣 First steps" and its day with the note. One TalkBack node. */
@Composable
private fun MomentCard(
    card: MomentCard,
    modifier: Modifier,
) {
    AdaptiveStack(
        DSSpacing.m.dp,
        modifier
            .fillMaxWidth()
            .background(DSColor.surface, DSShape.card)
            .semantics(mergeDescendants = true) {}
            .padding(DSSpacing.m.dp),
        verticalAlignment = Alignment.Top,
    ) {
        IconTile(painterResource(R.drawable.symbol_star_fill), DSColor.legendary)
        Column(Modifier.fillRest(), verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp)) {
            CardTitle(card.title.text(), DSColor.legendary)
            Text(card.subtitle.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary)
        }
    }
}

// iOS's dashed outline: the legendary tint at half, 1.5 pt, dashes of 6 and gaps of 4.
private const val OUTLINE_OPACITY = 0.5f
private const val OUTLINE_WIDTH = 1.5f
private const val DASH = 6f
private const val GAP = 4f
