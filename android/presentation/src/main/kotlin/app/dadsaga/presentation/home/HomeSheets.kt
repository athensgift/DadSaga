package app.dadsaga.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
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
import app.dadsaga.presentation.shared.DiscardQuestion
import app.dadsaga.presentation.shared.EntryDateRow
import app.dadsaga.presentation.shared.GuardedSheet
import app.dadsaga.presentation.shared.HidingSheet
import app.dadsaga.presentation.shared.JournalSection
import app.dadsaga.presentation.shared.LastJournalView
import app.dadsaga.presentation.shared.MomentEntry
import app.dadsaga.presentation.shared.PhotoLoader
import app.dadsaga.presentation.shared.PhotoSource
import app.dadsaga.presentation.shared.PhotoViewerContent
import app.dadsaga.presentation.shared.PhotoViewerRequest
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.SheetError
import app.dadsaga.presentation.shared.SheetTopRow
import app.dadsaga.presentation.shared.text

/**
 * The tip panel's fill: iOS's accent at 0.08 over the quest sheet's light ground, lighter than the measured wash, as
 * primary text on it reads better (ADR-0099 §5).
 */
private const val TIP_FILL_OPACITY = 0.08f

/** iOS's `@ScaledMetric(relativeTo: .caption) numberSize = 24`. */
private const val STEP_NUMBER_SIDE = 24

/**
 * Home's one sheet (ADR-0099 §5), a [GuardedSheet] for the card [sheet] holds, full height. When the view model closes
 * it, it hides with its animation, then leaves the composition. While home saves ([isSaving]: its own save, an Undo or
 * a title card's close, ADR-0100 §2) nothing closes it, and its button waits. With a note or photos not saved, each way
 * out asks first (ADR-0103 §10).
 *
 * @param photos reads the stored photos the sheet shows (ADR-0103 §9).
 */
@Composable
internal fun HomeSheetHost(
    sheet: HomeSheet?,
    isSaving: Boolean,
    photos: PhotoLoader,
    actions: HomeActions,
) {
    HidingSheet(sheet, { it.card.childID to it.card.id }) { drawn, isOpen, onGone ->
        GuardedSheet(
            isOpen = isOpen,
            isSaving = isSaving,
            hasUnsavedChanges = drawn.hasUnsavedChanges,
            onDismiss = actions::dismissSheet,
            onGone = onGone,
            // iOS's boss and first's sheets draw on the background ground, the quest sheet on the surface.
            containerColor = if (drawn.card is QuestDetail) DSColor.surface else DSColor.background,
            photos = photos,
            viewer = { viewerContent(drawn, it) },
            question = drawn.discardAsk?.let { question(drawn, actions) },
            // A new first's page goes back to the grid on Back (ADR-0104 §8); the scrim and a swipe still close it.
            onBack = if (drawn.isNewMomentPage) actions::backToFirsts else null,
        ) { onOpen ->
            CardSheetBody(drawn, isSaving && isOpen, photos, actions, onOpen)
        }
    }
}

/** The card's own content: a first's sheet brings its own top row; a quest or boss scrolls under Close. */
@Composable
private fun CardSheetBody(
    sheet: HomeSheet,
    saving: Boolean,
    photos: PhotoLoader,
    actions: HomeActions,
    onOpen: (PhotoViewerRequest) -> Unit,
) {
    when (val card = sheet.card) {
        is MomentCapture -> {
            MomentSheetContent(card, sheet, saving, photos, actions, onOpen)
        }

        is QuestDetail, is BossDetail -> {
            SheetTopRow(R.drawable.symbol_close, Strings.close.text(), null, !saving, actions::dismissSheet)
            Column(
                // Full height, as iOS's large sheet, whatever the card's length.
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (card is QuestDetail) QuestSheet(card, sheet, saving, photos, actions, onOpen)
                if (card is BossDetail) BossSheet(card, sheet, saving, photos, actions, onOpen)
            }
        }
    }
}

/** The sheet's one viewer: its draft's photos by their keys, else the last journal's stored ones. */
private fun viewerContent(
    sheet: HomeSheet,
    request: PhotoViewerRequest,
): PhotoViewerContent {
    val drafts =
        sheet.journal.photos.items
            .associate { it.key to it.source }
    val title =
        when (val card = sheet.card) {
            is QuestDetail -> card.title
            is BossDetail -> card.title
            is MomentCapture -> (card.step as? MomentStep.Details)?.page?.title ?: card.title
        }
    return PhotoViewerContent.of(title, request.keys.map { drafts[it] ?: PhotoSource.Stored(it) }, request.startIndex)
}

/**
 * "Discard the changes you just made?": Save only on a recorded first's page (ADR-0104 §8); a quest or boss records
 * only through its own button (ADR-0050 §2, ADR-0006).
 */
private fun question(
    sheet: HomeSheet,
    actions: HomeActions,
): DiscardQuestion {
    val recorded = sheet.momentPage?.page?.entry is MomentEntry.Recorded
    return DiscardQuestion(
        onDiscard = actions::discardChanges,
        onKeepEditing = actions::keepEditing,
        onSave = if (recorded) actions::saveMoment else null,
        canSave = sheet.journal.canRecord,
    )
}

/** "Did you do it?" for a quest, with its tip when it has one: centred, with wide margins. */
@Composable
private fun QuestSheet(
    quest: QuestDetail,
    sheet: HomeSheet,
    saving: Boolean,
    photos: PhotoLoader,
    actions: HomeActions,
    onOpen: (PhotoViewerRequest) -> Unit,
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
        quest.lastJournal?.let { LastJournalView(it, photos, onOpen) }
        quest.tip?.let { tip ->
            val accent = DSColor.accent
            StepsPanel(tip.title, tip.steps, accent, accent.copy(alpha = TIP_FILL_OPACITY))
        }
        // A safety note: big enough to read at a glance, not fine print.
        quest.footer?.let { Footer(it, TextAlign.Center) }
        // The quest sheet draws on the surface: the note on the background, so its field shows.
        JournalSection(sheet.journal, quest.title, photos, actions, DSColor.background, enabled = !saving, onOpen)
        EntryDateRow(quest.dateWindow, sheet.day ?: quest.dateWindow.latestDay, actions::setCardDay, enabled = !saving)
        SheetActions(sheet.error) {
            PrimaryButton(
                Strings.iDidIt.text(),
                onClick = actions::completeSelectedQuest,
                enabled = !saving && sheet.journal.canRecord,
            )
        }
    }
}

/** A boss fight: what is coming, a step-by-step survival guide, and "We made it through!"; leading, like its guide. */
@Composable
private fun BossSheet(
    boss: BossDetail,
    sheet: HomeSheet,
    saving: Boolean,
    photos: PhotoLoader,
    actions: HomeActions,
    onOpen: (PhotoViewerRequest) -> Unit,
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
        boss.lastJournal?.let { LastJournalView(it, photos, onOpen) }
        StepsPanel(Strings.survivalGuide, boss.guide, DSColor.boss, DSColor.surface)
        // The same safety note as on a quest's tip, under every guide.
        Footer(Strings.medicalDisclaimer, TextAlign.Start)
        val recorded = boss.recorded
        if (recorded == null) {
            // The boss sheet draws on the background: the note on the surface.
            JournalSection(sheet.journal, boss.title, photos, actions, DSColor.surface, enabled = !saving, onOpen)
            EntryDateRow(
                boss.dateWindow,
                sheet.day ?: boss.dateWindow.latestDay,
                actions::setCardDay,
                enabled = !saving,
            )
        }
        SheetActions(sheet.error) {
            if (recorded == null) {
                PrimaryButton(
                    Strings.weMadeItThrough.text(),
                    onClick = actions::defeatSelectedBoss,
                    enabled = !saving && sheet.journal.canRecord,
                )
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
