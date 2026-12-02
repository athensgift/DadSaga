package app.dadsaga.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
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
 * The selected child's adventure (ADR-0098 §7), as items of home's list: the child picker for several children, the
 * world, the empty message beyond the content, then today's quests and the world's bosses. The cards open nothing yet
 * (2.6b), so TalkBack reads each as one node with nothing promised.
 */
internal fun LazyListScope.adventureItems(
    content: HomeContent,
    onSelectChild: (UUID) -> Unit,
    itemModifier: Modifier,
) {
    if (content.childTabs.isNotEmpty()) {
        item(key = "picker") { ChildPicker(content, onSelectChild, itemModifier) }
    }
    if (content.worldTitle != null) {
        item(key = "world") { WorldHeader(content, itemModifier) }
    }
    content.emptyMessage?.let { message ->
        item(key = "empty") { EmptyAdventure(message, content.arrivalLine, content.worldTitle == null, itemModifier) }
    }
    items(content.cards, key = { "card-${it.kind}-${it.id}" }) { card ->
        AdventureCard(card, itemModifier.padding(bottom = DSSpacing.s.dp))
    }
}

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

/** A quest or a boss, with "BOSS" read where it is drawn. */
@Composable
private fun AdventureCard(
    card: HomeCard,
    modifier: Modifier,
) {
    val boss = card.kind == CardKind.BOSS
    QuestCard(
        title = card.title.text(),
        subtitle = card.subtitle.text(),
        icon = painterResource(card.symbol.drawable),
        modifier = modifier,
        badge = if (boss) Strings.boss.text() else null,
        style = if (boss) QuestCardStyle.BOSS else QuestCardStyle.QUEST,
        footnote = card.footnote?.text(),
        hint = card.hint?.text(),
        skill = card.skill?.text(),
    )
}
