package app.dadsaga.presentation.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import app.dadsaga.designsystem.IconLabel
import app.dadsaga.designsystem.QuestCard
import app.dadsaga.designsystem.QuestCardStyle
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ChildPicker
import app.dadsaga.presentation.shared.ContentUnavailableContent
import app.dadsaga.presentation.shared.drawable
import app.dadsaga.presentation.shared.text
import java.util.UUID
import app.dadsaga.designsystem.R as DesignR

/**
 * The selected child's adventure (ADR-0098 §7, ADR-0099 §6), as items of home's list: the child picker for several
 * children, a new title's card (ADR-0100 §6), the world, the empty message beyond the content, today's quests and
 * the world's bosses, each a button that opens its sheet, or folded once done (ADR-0102), then "When life changes".
 */
internal fun LazyListScope.adventureItems(
    state: HomeViewState.Loaded,
    actions: HomeActions,
    itemModifier: Modifier,
) {
    val content = state.content
    if (content.childTabs.isNotEmpty()) {
        item(key = "picker") {
            ChildPicker(
                content.childTabs,
                content.selectedChildID,
                content.selectedChildLine,
                actions::selectChild,
                itemModifier,
            )
        }
    }
    state.titleCard?.let { card ->
        // The first of the offers, after the picker and before the world (ADR-0100 §6).
        item(key = "offer") {
            OfferCard(
                card,
                actions::closeTitleCard,
                Modifier.animateItem().then(itemModifier).padding(bottom = DSSpacing.m.dp),
            )
        }
    }
    state.sagaOffer?.let { offer ->
        // Where the title's card was: home shows one at a time, the film's before the reminder's (ADR-0123 §9).
        item(key = "film") {
            OfferCard(
                offer,
                actions::answerSagaOffer,
                Modifier.animateItem().then(itemModifier).padding(bottom = DSSpacing.m.dp),
            )
        }
    }
    state.reminderOffer?.let { offer ->
        // Where the title's card was: home shows one at a time.
        item(key = "reminder") {
            OfferCard(
                offer,
                actions::answerReminderOffer,
                Modifier.animateItem().then(itemModifier).padding(bottom = DSSpacing.m.dp),
            )
        }
    }
    if (content.worldTitle != null) {
        item(key = "world") { WorldHeader(content, actions::showCurrentWorld, itemModifier) }
    }
    content.emptyMessage?.let { message ->
        item(key = "empty") { EmptyAdventure(message, content.arrivalLine, content.worldTitle == null, itemModifier) }
    }
    items(content.cards, key = { "card-${it.kind}-${it.id}" }) { card ->
        AdventureCard(card, state, itemModifier.padding(bottom = DSSpacing.s.dp), actions)
    }
    if (content.situational.isNotEmpty()) {
        item(key = "situational") {
            SituationalRow(
                content.situational,
                state,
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
    state: HomeViewState.Loaded,
    actions: HomeActions,
    modifier: Modifier,
) {
    val open = state.situationalOpen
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
                painterResource(DesignR.drawable.symbol_chevron_right),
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
                cards.forEach { AdventureCard(it, state, Modifier, actions) }
            }
        }
    }
}

/** iOS's row is at least 50 pt high. */
private const val SITUATIONAL_MIN_HEIGHT = 50

/** The chevron points at the cards while they show. */
private const val QUARTER_TURN = 90f

/**
 * The world's name as a heading, its motto, and the arrival line under the world it is about (ADR-0053 §1). A world
 * ahead says when it is ideal, and a world chosen on the map offers the way back to the current one (ADR-0106 §3).
 */
@Composable
private fun WorldHeader(
    content: HomeContent,
    onShowCurrentWorld: () -> Unit,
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
        content.idealLine?.let {
            Text(it.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary)
        }
        content.arrivalLine?.let {
            Text(it.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary)
        }
        if (content.showsAnotherWorld) {
            TextButton(onClick = onShowCurrentWorld, contentPadding = PaddingValues(0.dp)) {
                IconLabel(
                    Strings.backToTheCurrentWorld.text(),
                    painterResource(R.drawable.symbol_undo),
                    DSColor.accent,
                    font = DSFont.subheadline,
                )
            }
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

/**
 * A quest or a boss, with "BOSS" read where it is drawn; a tap opens its sheet. A done one shows folded to one row,
 * which a tap opens whole (ADR-0102 §4): one button either way, so TalkBack's focus stays on it as it opens, and the
 * folded row offers TalkBack's expand action with "Shows the whole card" (§5). The card grows and shrinks with home's
 * spring when the dad opens it or records it again, or the visit ends, and at once when a read changes what is done,
 * as iOS's `motion(_:value:)` on the opened cards; none with the system's animations off, Compose's
 * `MotionDurationScale` at 0 (ADR-0095).
 */
@Composable
private fun AdventureCard(
    card: HomeCard,
    state: HomeViewState.Loaded,
    modifier: Modifier,
    actions: HomeActions,
) {
    val boss = card.kind == CardKind.BOSS
    val folded = state.isFolded(card)
    // The dad's opening, his recording again and the visit's end change this; a read changes only what is done. The
    // size springs only in the composition that draws a change of it, as iOS's animation keyed on the opened cards.
    val opened = card.id in state.openedDoneCards
    var drawnOpened by remember { mutableStateOf(opened) }
    val byTheDad = drawnOpened != opened
    SideEffect { drawnOpened = opened }
    val expandLabel = Strings.showWholeCard.text()
    val open = { actions.openDoneCard(card.id) }
    QuestCard(
        title = card.title.text(),
        subtitle = card.subtitle.text(),
        icon = card.symbol.drawable,
        modifier =
            modifier
                .animateContentSize(if (byTheDad) iosSpring(FOLD_RESPONSE, FOLD_DAMPING) else snap())
                .semantics {
                    if (folded) {
                        expand(expandLabel) {
                            open()
                            true
                        }
                    }
                },
        onClick = { if (folded) open() else actions.selectCard(card.id) },
        badge = if (boss) Strings.boss.text() else null,
        style = if (boss) QuestCardStyle.BOSS else QuestCardStyle.QUEST,
        footnote = card.doneLine?.text(),
        hint = card.hint?.text(),
        skill = card.skill?.text(),
        folded = folded,
    )
}

/** Home's spring on iOS, `.spring(response: 0.35, dampingFraction: 0.8)`. */
private const val FOLD_RESPONSE = 0.35
private const val FOLD_DAMPING = 0.8f
