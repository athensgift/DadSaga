package app.dadsaga.presentation.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.QuestCard
import app.dadsaga.designsystem.QuestCardStyle
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ContentUnavailableContent
import app.dadsaga.presentation.shared.text
import java.util.UUID

/**
 * The selected child's adventure (ADR-0098 §7, ADR-0099 §6), as items of home's list: the child picker for several
 * children, a new title's card (ADR-0100 §6), the world, the empty message beyond the content, today's quests and
 * the world's bosses, each a button that opens its sheet, then "When life changes".
 */
internal fun LazyListScope.adventureItems(
    content: HomeContent,
    titleCard: TitleCard?,
    situationalOpen: Boolean,
    actions: HomeActions,
    itemModifier: Modifier,
) {
    if (content.childTabs.isNotEmpty()) {
        item(key = "picker") { ChildPicker(content, actions::selectChild, itemModifier) }
    }
    titleCard?.let { card ->
        // The first of the offers, after the picker and before the world (ADR-0100 §6).
        item(key = "offer") {
            OfferCard(
                card,
                actions::closeTitleCard,
                Modifier.animateItem().then(itemModifier).padding(bottom = DSSpacing.m.dp),
            )
        }
    }
    if (content.worldTitle != null) {
        item(key = "world") { WorldHeader(content, itemModifier) }
    }
    content.emptyMessage?.let { message ->
        item(key = "empty") { EmptyAdventure(message, content.arrivalLine, content.worldTitle == null, itemModifier) }
    }
    items(content.cards, key = { "card-${it.kind}-${it.id}" }) { card ->
        AdventureCard(card, itemModifier.padding(bottom = DSSpacing.s.dp), actions::selectCard)
    }
    if (content.situational.isNotEmpty()) {
        item(key = "situational") {
            SituationalRow(
                content.situational,
                situationalOpen,
                actions,
                itemModifier.padding(top = DSSpacing.s.dp, bottom = DSSpacing.s.dp),
            )
        }
    }
}

/**
 * "When life changes" (ADR-0053 §5), iOS's `DisclosureGroup`: one row on the surface, closed, its bosses inside. No
 * count. TalkBack hears the header as one node with the action that matches, expand or collapse, and says the state
 * itself.
 */
@Composable
private fun SituationalRow(
    cards: List<HomeCard>,
    open: Boolean,
    actions: HomeActions,
    modifier: Modifier,
) {
    val turn by animateFloatAsState(if (open) QUARTER_TURN else 0f, label = "chevron")
    Column(modifier.clip(DSShape.card).background(DSColor.surface)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = SITUATIONAL_MIN_HEIGHT.dp)
                .clickable(role = Role.Button) { actions.setSituationalOpen(!open) }
                .semantics(mergeDescendants = true) {
                    if (open) {
                        collapse {
                            actions.setSituationalOpen(false)
                            true
                        }
                    } else {
                        expand {
                            actions.setSituationalOpen(true)
                            true
                        }
                    }
                }.padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                Strings.whenLifeChanges.text(),
                Modifier.weight(1f),
                style = DSFont.headline.style,
                color = DSColor.textPrimary,
            )
            Icon(
                painterResource(R.drawable.symbol_chevron_right),
                contentDescription = null,
                modifier = Modifier.rotate(turn),
                tint = DSColor.textSecondary,
            )
        }
        AnimatedVisibility(open) {
            Column(
                Modifier.padding(start = DSSpacing.m.dp, end = DSSpacing.m.dp, bottom = DSSpacing.s.dp),
                verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
            ) {
                cards.forEach { AdventureCard(it, Modifier, actions::selectCard) }
            }
        }
    }
}

/** iOS's row is at least 50 pt high. */
private const val SITUATIONAL_MIN_HEIGHT = 50

/** The chevron points at the cards while they show. */
private const val QUARTER_TURN = 90f

/** Whose world and quests show: one segment per child, the name on one line, then the chosen child's name and age. */
@Composable
private fun ChildPicker(
    content: HomeContent,
    onSelect: (UUID) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier.padding(bottom = DSSpacing.s.dp * 2),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            content.childTabs.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = tab.id == content.selectedChildID,
                    onClick = { onSelect(tab.id) },
                    shape = SegmentedButtonDefaults.itemShape(index, content.childTabs.size),
                    // No check mark: the selection's fill says it, and the names keep the room.
                    icon = {},
                    label = { Text(tab.name.text(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
        content.selectedChildLine?.let {
            Text(it.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary)
        }
    }
}

/** The world's name as a heading, its motto, and the arrival line under the world it is about (ADR-0053 §1). */
@Composable
private fun WorldHeader(
    content: HomeContent,
    modifier: Modifier,
) {
    Column(
        modifier.padding(bottom = DSSpacing.s.dp * 2),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
    ) {
        content.worldTitle?.let {
            Text(
                it.text(),
                Modifier.semantics { heading() },
                style = DSFont.title.style,
                color = DSColor.textPrimary,
            )
        }
        content.worldTagline?.let {
            Text(it.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary)
        }
        content.arrivalLine?.let {
            Text(it.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary)
        }
    }
}

/**
 * Beyond the content: the map's symbol and the message, centred, and the arrival line when no world says it
 * (iOS's `ContentUnavailableView`, inline).
 */
@Composable
private fun EmptyAdventure(
    message: LocalizedText,
    arrivalLine: LocalizedText?,
    withArrivalLine: Boolean,
    modifier: Modifier,
) {
    Column(modifier.padding(vertical = DSSpacing.l.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { ContentUnavailableContent(painterResource(R.drawable.symbol_map), message.text()) }
        // iOS's ArrivalLine under the message: subheadline, close to it.
        arrivalLine?.takeIf { withArrivalLine }?.let {
            Text(
                it.text(),
                Modifier.padding(top = DSSpacing.xs.dp),
                style = DSFont.subheadline.style,
                color = DSColor.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** A quest or a boss, with "BOSS" read where it is drawn; a tap opens its sheet. */
@Composable
private fun AdventureCard(
    card: HomeCard,
    modifier: Modifier,
    onSelect: (String) -> Unit,
) {
    val boss = card.kind == CardKind.BOSS
    QuestCard(
        title = card.title.text(),
        subtitle = card.subtitle.text(),
        icon = painterResource(card.symbol.drawable),
        modifier = modifier,
        onClick = { onSelect(card.id) },
        badge = if (boss) Strings.boss.text() else null,
        style = if (boss) QuestCardStyle.BOSS else QuestCardStyle.QUEST,
        footnote = card.footnote?.text(),
        hint = card.hint?.text(),
        skill = card.skill?.text(),
    )
}
