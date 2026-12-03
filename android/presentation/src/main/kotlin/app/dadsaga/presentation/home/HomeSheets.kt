@file:OptIn(ExperimentalMaterial3Api::class)

package app.dadsaga.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.DSTint
import app.dadsaga.designsystem.IconLabel
import app.dadsaga.designsystem.PrimaryButton
import app.dadsaga.designsystem.isAccessibilityTextSize
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.SheetError
import app.dadsaga.presentation.shared.text

/**
 * The tip panel's fill: iOS's accent at 0.08 over the quest sheet's light ground, lighter than the measured wash, as
 * primary text on it reads better (ADR-0099 §5).
 */
private const val TIP_FILL_OPACITY = 0.08f

/** iOS's `@ScaledMetric(relativeTo: .caption) numberSize = 24`. */
private const val STEP_NUMBER_SIDE = 24

/**
 * Home's one sheet (ADR-0099 §5): a Material modal bottom sheet, full height, for the card [sheet] holds. When the view
 * model closes it, it hides with its animation, then leaves the composition. While home saves ([isSaving]: its own
 * save, an Undo or a title card's close, ADR-0100 §2) nothing closes it: not a swipe, Back, the scrim nor its close
 * button, and its button waits.
 */
@Composable
internal fun HomeSheetHost(
    sheet: HomeSheet?,
    isSaving: Boolean,
    actions: HomeActions,
) {
    // The sheet last shown, drawn while it hides after the view model closed it.
    var last by remember { mutableStateOf<HomeSheet?>(null) }
    LaunchedEffect(sheet) { if (sheet != null) last = sheet }
    val drawn = sheet ?: last ?: return
    key(drawn.card.id) {
        CardSheet(drawn, isOpen = sheet != null, isSaving, actions, onGone = { last = null })
    }
}

@Composable
private fun CardSheet(
    sheet: HomeSheet,
    isOpen: Boolean,
    isSaving: Boolean,
    actions: HomeActions,
    onGone: () -> Unit,
) {
    // A closed sheet may close while home still saves; it is hiding, which nothing should veto.
    val saving = isSaving && isOpen
    val savingNow by rememberUpdatedState(saving)
    val state =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            confirmValueChange = { it != SheetValue.Hidden || !savingNow },
        )
    LaunchedEffect(isOpen) {
        if (!isOpen) {
            state.hide()
            onGone()
        }
    }
    val boss = sheet.card is BossDetail
    ModalBottomSheet(
        onDismissRequest = { if (isOpen) actions.dismissSheet() else onGone() },
        sheetState = state,
        sheetGesturesEnabled = !saving,
        // iOS's boss sheet draws on the background ground, its guide on the surface; the quest sheet on the surface.
        containerColor = if (boss) DSColor.background else DSColor.surface,
        properties =
            ModalBottomSheetProperties(
                shouldDismissOnBackPress = !saving,
                shouldDismissOnClickOutside = !saving,
            ),
        // The drag handle already sits below the status bar at full height: the content takes no top inset again.
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
            )
        },
    ) {
        CloseRow(enabled = !saving, onClose = actions::dismissSheet)
        Column(
            // Full height, as iOS's large sheet, whatever the card's length.
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (val card = sheet.card) {
                is QuestDetail -> QuestSheet(card, sheet, saving, actions::completeSelectedQuest)
                is BossDetail -> BossSheet(card, sheet, saving, actions::defeatSelectedBoss)
            }
        }
    }
}

/** iOS's `Button(role: .close)` in the cancellation place: at the start, waiting while the sheet saves. */
@Composable
private fun CloseRow(
    enabled: Boolean,
    onClose: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = DSSpacing.s.dp)) {
        IconButton(onClick = onClose, enabled = enabled) {
            Icon(painterResource(R.drawable.symbol_close), contentDescription = Strings.close.text())
        }
    }
}

/** "Did you do it?" for a quest, with its tip when it has one: centred, with wide margins. */
@Composable
private fun QuestSheet(
    quest: QuestDetail,
    sheet: HomeSheet,
    saving: Boolean,
    onConfirm: () -> Unit,
) {
    Column(
        Modifier
            .widthIn(max = ReadableWidth + (DSSpacing.l * 2).dp)
            .fillMaxWidth()
            .padding(start = DSSpacing.l.dp, end = DSSpacing.l.dp, bottom = DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RewardPill(quest.reward, DSColor.accent)
        SheetTitle(quest.title, TextAlign.Center)
        SheetBody(quest.description, TextAlign.Center)
        quest.tip?.let { tip ->
            val accent = DSColor.accent
            StepsPanel(tip.title, tip.steps, accent, accent.copy(alpha = TIP_FILL_OPACITY))
        }
        // A safety note: big enough to read at a glance, not fine print.
        quest.footer?.let { Footer(it, TextAlign.Center) }
        SheetActions(sheet.error) {
            PrimaryButton(Strings.iDidIt.text(), onClick = onConfirm, enabled = !saving)
        }
    }
}

/** A boss fight: what is coming, a step-by-step survival guide, and "We made it through!"; leading, like its guide. */
@Composable
private fun BossSheet(
    boss: BossDetail,
    sheet: HomeSheet,
    saving: Boolean,
    onConfirm: () -> Unit,
) {
    Column(
        Modifier
            .widthIn(max = ReadableWidth + (DSSpacing.m * 2).dp)
            .fillMaxWidth()
            .padding(DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
    ) {
        RewardPill(boss.reward, DSColor.boss)
        SheetTitle(boss.title, TextAlign.Start)
        SheetBody(boss.intro, TextAlign.Start)
        StepsPanel(Strings.survivalGuide, boss.guide, DSColor.boss, DSColor.surface)
        // The same safety note as on a quest's tip, under every guide.
        Footer(Strings.medicalDisclaimer, TextAlign.Start)
        SheetActions(sheet.error) {
            val recorded = boss.recorded
            if (recorded == null) {
                PrimaryButton(Strings.weMadeItThrough.text(), onClick = onConfirm, enabled = !saving)
            } else {
                IconLabel(
                    recorded.text(),
                    painterResource(R.drawable.symbol_military_tech),
                    DSColor.xp,
                    Modifier.padding(vertical = DSSpacing.s.dp),
                    font = DSFont.headline,
                )
            }
        }
    }
}

@Composable
private fun SheetTitle(
    title: LocalizedText,
    align: TextAlign,
) {
    Text(
        title.text(),
        Modifier.fillMaxWidth().semantics { heading() },
        style = DSFont.title.style,
        color = DSColor.textPrimary,
        textAlign = align,
    )
}

@Composable
private fun SheetBody(
    text: LocalizedText,
    align: TextAlign,
) {
    Text(
        text.text(),
        Modifier.fillMaxWidth(),
        style = DSFont.body.style,
        color = DSColor.textSecondary,
        textAlign = align,
    )
}

@Composable
private fun Footer(
    text: LocalizedText,
    align: TextAlign,
) {
    Text(
        text.text(),
        Modifier.fillMaxWidth(),
        style = DSFont.subheadline.style,
        color = DSColor.textSecondary,
        textAlign = align,
    )
}

/** Why a save failed, then the sheet's button or what it recorded, centred. */
@Composable
private fun SheetActions(
    error: LocalizedText?,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(top = DSSpacing.s.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SheetError(error?.text())
        content()
    }
}

/**
 * Numbered "how to" steps on a panel, iOS's `StepsPanel`: a boss's survival guide or a quest's tip, one look for both.
 * Each step is one TalkBack node, its number read before it.
 */
@Composable
private fun StepsPanel(
    title: LocalizedText,
    steps: List<LocalizedText>,
    tint: Color,
    fill: Color,
) {
    val side = scaled(STEP_NUMBER_SIDE, DSFont.caption)
    Column(
        Modifier
            .fillMaxWidth()
            .background(fill, DSShape.card)
            .padding(DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
    ) {
        Text(
            title.text(),
            Modifier.semantics { heading() },
            style = DSFont.headline.style,
            color = DSColor.textPrimary,
        )
        steps.forEachIndexed { index, step ->
            Row(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
            ) {
                Text(
                    "${index + 1}",
                    Modifier
                        .alignByBaseline()
                        .size(side)
                        .background(tint, CircleShape)
                        .wrapContentSize(),
                    style = DSFont.caption.style,
                    color = DSColor.onTint,
                )
                Text(
                    step.text(),
                    Modifier.alignByBaseline().weight(1f),
                    style = DSFont.body.style,
                    color = DSColor.textPrimary,
                )
            }
        }
    }
}

/**
 * The skill a quest grows or the badge a boss brings, never XP: caption in [tint] on its own wash, a capsule, and a
 * rounded rectangle at the accessibility sizes, where it may wrap.
 */
@Composable
private fun RewardPill(
    text: LocalizedText,
    tint: Color,
) {
    val shape = if (isAccessibilityTextSize()) DSShape.tile else CircleShape
    Box(
        Modifier
            .background(tint.copy(alpha = DSTint.washOpacity.toFloat()), shape)
            .padding(horizontal = DSSpacing.s.dp, vertical = DSSpacing.xs.dp),
    ) {
        Text(text.text(), style = DSFont.caption.style, color = tint)
    }
}
