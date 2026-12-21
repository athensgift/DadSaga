package app.dadsaga.presentation.home

import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildFeatures
import app.dadsaga.heroart.ChildGender
import app.dadsaga.heroart.ChildTrait
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.heroart.HeroItem
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.shared.CardSymbol
import app.dadsaga.presentation.shared.ChildTab
import app.dadsaga.presentation.shared.CompanionStage
import app.dadsaga.presentation.shared.EntryDateDraft
import app.dadsaga.presentation.shared.EntryDateWindow
import app.dadsaga.presentation.shared.EntryDeletionPrompt
import app.dadsaga.presentation.shared.JournalDraft
import app.dadsaga.presentation.shared.LastJournal
import app.dadsaga.presentation.shared.MomentDetails
import app.dadsaga.presentation.shared.MomentPage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * What home shows (ADR-0098 §4), iOS's `HomeViewState`: plain values, `:heroart`'s enums and [LocalizedText], never a
 * Domain type or a resolved string. The fixed labels ("BOSS", "Legendary moments") are read where they are drawn.
 */
sealed interface HomeViewState {
    /** Something saves, or the sheet holds changes the dad hasn't saved: a link waits (ADR-0050 §4). */
    val holdsLinks: Boolean get() = this is Loaded && (isSaving || sheet?.hasUnsavedChanges == true)

    /** Home's query is being read: the ground only. */
    data object Loading : HomeViewState

    /** No profile, or the first read failed. */
    data class Failed(
        val message: LocalizedText,
        val retry: LocalizedText,
    ) : HomeViewState

    /**
     * Home on screen (ADR-0099 §3).
     *
     * @property sheet the quest or boss sheet open on it, with its save; `null` when none is.
     * @property situationalOpen whether "When life changes" is open. The view model closes it when home's visit ends:
     *   Adventure shown again, another child chosen, or a read that brings another child or world; a save, coming back
     *   and midnight keep it as the dad left it (ADR-0053 §5).
     * @property openedDoneCards the done cards the dad opened on this visit, by id: they show whole until the visit
     *   ends, as [situationalOpen] does, or he records the quest again (ADR-0102 §4).
     * @property isSaving iOS's `isCompleting` (ADR-0100 §2): a sheet's save, an Undo or a title card's close is under
     *   way. A second write does nothing meanwhile, and an open sheet neither closes nor records.
     * @property titleCard the calm card for a new title (ADR-0055 §6), until the dad closes it.
     * @property sagaOffer the one offer of a film for a birthday or a world grown out of (ADR-0037 §5), until the dad
     *   answers it; it waits behind a title card.
     * @property reminderOffer the one offer of a weekly reminder (ADR-0024 §3), until the dad answers it; it waits
     *   behind a title card and the film's offer, so home shows one at a time.
     * @property asksForNotifications the dad said yes: the screen shows the system's dialog, once (ADR-0111 §7).
     * @property celebration what the card just recorded grew, for 2.2 seconds.
     * @property undo "Saved · Undo" for the last card recorded, for a few seconds (ADR-0021).
     * @property news what TalkBack hasn't heard yet (ADR-0100 §9); `null` while a sheet is open.
     * @property awaitsChoice the map chose another world or child while Adventure was away: home's content is what
     *   it showed before, so the screen draws only the ground until the read for the choice ends (ADR-0106, as built).
     */
    data class Loaded(
        val content: HomeContent,
        val sheet: HomeSheet? = null,
        val situationalOpen: Boolean = false,
        val openedDoneCards: Set<String> = emptySet(),
        val isSaving: Boolean = false,
        val titleCard: TitleCard? = null,
        val sagaOffer: SagaFilmOffer? = null,
        val reminderOffer: ReminderOffer? = null,
        val asksForNotifications: Boolean = false,
        val celebration: Celebration? = null,
        val undo: UndoOffer? = null,
        val news: SpokenNews? = null,
        val awaitsChoice: Boolean = false,
    ) : HomeViewState {
        /** A done card shows as one row, unless the dad opened it on this visit (ADR-0102). */
        fun isFolded(card: HomeCard): Boolean = card.isDone && card.id !in openedDoneCards

        /** Home's visit ended (ADR-0053 §5, ADR-0102 §4): "When life changes" closes and every done card folds. */
        fun newVisit(): Loaded = copy(situationalOpen = false, openedDoneCards = emptySet())
    }
}

/**
 * What a card just recorded grew (ADR-0100 §3), iOS's `Celebration`: the skill, a boss's badge or a first, never XP, a
 * level or a title, which has its own card (ADR-0055 §6).
 *
 * @property id new with every celebration, so the screen plays its burst, haptic and cheers once per id.
 * @property skill "Your patience grew".
 * @property badge a boss's badge.
 * @property moment a first's name (2.6d).
 */
data class Celebration(
    val id: Int,
    val skill: LocalizedText?,
    val badge: LocalizedText?,
    val moment: LocalizedText? = null,
) {
    /** How big a moment this is, which sets the burst and the haptic. */
    enum class Highlight { QUEST, BOSS, MOMENT }

    val highlight: Highlight
        get() =
            when {
                moment != null -> Highlight.MOMENT
                badge != null -> Highlight.BOSS
                else -> Highlight.QUEST
            }

    /** Everything the badge shows, in its order, for TalkBack. */
    val announcement: LocalizedText
        get() = LocalizedText.Joined(listOfNotNull(skill, badge, moment), ", ")

    /**
     * The haptic this celebration plays beside the dad's cheer, iOS's rule: none for a quest, whose cheer already taps;
     * none at all when the dad turned haptics off (ADR-0030). On Android home plays the cheer's tap or this one in its
     * place (ADR-0100 §7, as built).
     */
    fun haptic(isEnabled: Boolean): CelebrationHaptic? =
        if (!isEnabled) {
            null
        } else {
            when (highlight) {
                Highlight.QUEST -> null
                Highlight.BOSS -> CelebrationHaptic.HEAVY
                Highlight.MOMENT -> CelebrationHaptic.SUCCESS
            }
        }
}

/** iOS's two celebration haptics; the screen maps both to Android's "confirm" (ADR-0100 §7). */
enum class CelebrationHaptic { HEAVY, SUCCESS }

/**
 * "Saved · Undo", iOS's `UndoOffer`. "Saved", "Couldn't undo…" and "Undo" are read where drawn; the entry it takes
 * back stays in the view model.
 *
 * @property id its celebration's.
 * @property didFail undoing failed: the entry is still there, and the bar says so.
 */
data class UndoOffer(
    val id: Int,
    val didFail: Boolean = false,
)

/**
 * The calm card for a new title (ADR-0055 §6, ADR-0059 §1), iOS's `TitleCard`: "You became “Steady hands”.", "Level
 * 4", "You got: Changing bag." No confetti, no haptic, nothing about the next title. "Nice" is read where drawn.
 *
 * @property titleID the title the card is for, remembered when it is closed.
 * @property message what the titles since the last card brought the hero; `null` when nothing is new on him.
 */
data class TitleCard(
    val titleID: String,
    val title: LocalizedText,
    val level: LocalizedText,
    val message: LocalizedText?,
) {
    /** What TalkBack hears once: the heading, the level with a full stop, then what the hero got. */
    val announcement: LocalizedText
        get() =
            LocalizedText.Joined(
                listOfNotNull(title, LocalizedText.Joined(listOf(level, LocalizedText.Verbatim(".")), ""), message),
                " ",
            )
}

/**
 * The one calm offer of a weekly reminder, shown once the dad has done his first quest (ADR-0024 §3). Its title and
 * its two answers are read where drawn.
 *
 * @property message when it would come, and that nothing more does.
 */
data class ReminderOffer(
    val message: LocalizedText,
)

/**
 * What TalkBack reads of home's news (ADR-0100 §9), iOS's `SpokenNews`: the celebration, a new title's card, or both
 * in one, so neither cuts the other off.
 */
data class SpokenNews(
    val text: LocalizedText,
    val celebrationID: Int?,
    val titleID: String?,
)

/**
 * Home for the selected child. No XP, no next title, no streak, no deadline and no total of firsts (ADR-0006).
 *
 * @property heroTitle the hero class's title, or "Hero" without one: the large title, and the dad's name for TalkBack.
 * @property heroTagline the hero's motto; `null` while the child shown is not born yet.
 * @property companionLine one child: "Νίκος · 10 μηνών"; several, their names.
 * @property childTabs one per child when there are several; empty for one child.
 * @property selectedChildLine the selected child's name and age, several children only.
 * @property title the dad's level and title (ADR-0059 §1); `null` without titles.
 * @property arrivalLine how to say a child not born yet has arrived (ADR-0053 §1).
 * @property emptyMessage instead of the cards, beyond the content.
 * @property cards today's quests, then the world's bosses.
 * @property situational the shown world's bosses for when life changes (ADR-0053 §5), as boss cards in one closed row;
 *   empty, no row.
 * @property idealLine when a world ahead is ideal, from its start (ADR-0061 §3); `null` for any other world.
 * @property showsAnotherWorld a world chosen on the map shows, not the current one: home offers the way back
 *   (ADR-0106 §3).
 */
data class HomeContent(
    val heroTitle: LocalizedText,
    val hero: HomeHero,
    val heroTagline: LocalizedText?,
    val companionLine: LocalizedText,
    val companions: List<Companion>,
    val selectedChildID: UUID,
    val childTabs: List<ChildTab>,
    val selectedChildLine: LocalizedText?,
    val title: TitleLine?,
    val skills: SkillMarks,
    val worldTitle: LocalizedText?,
    val worldTagline: LocalizedText?,
    val arrivalLine: LocalizedText?,
    val emptyMessage: LocalizedText?,
    val cards: List<HomeCard>,
    val situational: List<HomeCard>,
    val moments: Moments,
    val idealLine: LocalizedText? = null,
    val showsAnotherWorld: Boolean = false,
)

/**
 * The dad as drawn: his class's look, his skin, his own features, the gear he wears and one medal per boss beaten with
 * any child.
 */
data class HomeHero(
    val style: HeroStyle,
    val skin: AvatarSkin,
    val features: HeroFeatures,
    val items: List<HeroItem>,
    val medals: Int,
)

/**
 * A child as drawn beside the dad, iOS's `CompanionModel`.
 *
 * @property spokenName what TalkBack reads: the name, or "Name, on the way" before the birth.
 */
data class Companion(
    val id: UUID,
    val spokenName: LocalizedText,
    val stage: CompanionStage,
    val gender: ChildGender,
    val skin: AvatarSkin,
    val features: ChildFeatures,
    val traits: Set<ChildTrait>,
)

/** "Level 4 · Steady hands", spoken "Level 4, Steady hands" (ADR-0059 §1). */
data class TitleLine(
    val text: LocalizedText,
    val spoken: LocalizedText,
)

/**
 * The dad's four skills in their order (ADR-0059 §2). No number, no XP.
 *
 * @property spoken "Your skills, Care, Play, Patience, and Resilience": the row as one TalkBack node.
 */
data class SkillMarks(
    val spoken: LocalizedText,
    val marks: List<SkillMark>,
)

/**
 * One skill's mark: its symbol from the cards, its name, and its growth, from 0 up to, never reaching, 1. After a card
 * it stays where it was until the card's celebration has gone (ADR-0059 §2).
 *
 * @property rises how many times the mark has risen after a celebration: a growth that changes with it rises gently,
 *   any other change (an Undo's, a deletion's) is drawn at once.
 */
data class SkillMark(
    val symbol: CardSymbol,
    val name: LocalizedText,
    val growth: Double,
    val rises: Int = 0,
)

enum class CardKind { QUEST, BOSS }

/**
 * A quest or a boss on home, iOS's `CardModel`. A boss's "BOSS" badge is read where it is drawn, from [kind].
 *
 * @property doneLine the "done" line: "Done 3 times", or "Defeated · badge" once recorded with this child; `null` while
 *   the card isn't done. A done card shows folded to one row on home until the dad opens it (ADR-0102).
 * @property hint the tip's title, for a quest with a tip.
 * @property skill the skill a quest grows; `null` for a boss.
 */
data class HomeCard(
    val id: String,
    val kind: CardKind,
    val title: LocalizedText,
    val subtitle: LocalizedText,
    val symbol: CardSymbol,
    val doneLine: LocalizedText?,
    val hint: LocalizedText?,
    val skill: LocalizedText?,
) {
    /** Done at least once by the dad for this child: a quest done, a boss recorded. */
    val isDone: Boolean
        get() = doneLine != null
}

/**
 * The selected child's legendary moments.
 *
 * @property count how many are captured, with no total (ADR-0020 §4).
 * @property cards newest first.
 * @property emptyText shown while nothing is captured.
 * @property canCapture some first offered at the child's age is not captured yet: the "+" shows. Never said as
 *   "complete" or as a count (ADR-0006).
 */
data class Moments(
    val count: Int,
    val cards: List<MomentCard>,
    val emptyText: LocalizedText,
    val canCapture: Boolean = true,
)

/**
 * A captured first: "👣 First steps" over "5 Mar 2026 · what he wrote", its cover the first of [photoIDs] (ADR-0103,
 * "2.6d-iii, as built" D2).
 *
 * @property photoIDs every photo, in order, for the viewer.
 * @property photoCount "3 photos", the cover's spoken state; `null` without photos.
 */
data class MomentCard(
    val id: UUID,
    val title: LocalizedText,
    val subtitle: LocalizedText,
    val photoIDs: List<String> = emptyList(),
    val photoCount: LocalizedText? = null,
)

/**
 * The one sheet home shows (ADR-0099 §3), iOS's `HomeSheet`, with the note and photos the dad may leave (ADR-0103 §9).
 * While [HomeViewState.Loaded.isSaving] nothing closes it, its journal waits and its button waits (ADR-0100 §2).
 *
 * @property error "Couldn't save" (or "Couldn't delete"), after a save failed; the sheet stays open, its draft whole.
 * @property journal the note and photos not saved yet, new with each sheet and each first's page.
 * @property day the day the dad picked for a quest or a boss; `null` for today, which is also what picking today gives
 *   (ADR-0147).
 * @property discardAsk "Discard the changes you just made?" shows (ADR-0103 §10), and what Discard then does: Close,
 *   the scrim or a swipe close the sheet; Back on a new first's page returns to the grid (ADR-0104 §8).
 */
data class HomeSheet(
    val card: SheetCard,
    val error: LocalizedText? = null,
    val journal: JournalDraft = JournalDraft(),
    val discardAsk: DiscardAsk? = null,
    val day: LocalDate? = null,
) {
    /** The day the dad picked for a quest or a boss; today is the default, not a change. */
    fun withDay(picked: LocalDate): HomeSheet = copy(day = picked.takeIf { it != card.dateWindow?.latestDay })

    /** When a quest or a boss is recorded: [now], or the day picked at its time of day, never after [now]. */
    fun recordedAt(
        now: Instant,
        zone: ZoneId,
    ): Instant = day?.let { card.dateWindow?.instant(it, now, now, zone) } ?: now

    /**
     * What a way out would lose: the journal's changes, a quest's or a boss's day other than today, or a first's date
     * moved by hand or by a photo.
     */
    val hasUnsavedChanges: Boolean
        get() {
            val page = (card as? MomentCapture)?.step as? MomentStep.Details
            return journal.hasUnsavedChanges || day != null || page?.date?.hasMoved(journal.photos) == true
        }
}

/** The days a quest or a boss can be dated; `null` for a first, whose page has its own date. */
val SheetCard.dateWindow: EntryDateWindow?
    get() =
        when (this) {
            is QuestDetail -> dateWindow
            is BossDetail -> dateWindow
            is MomentCapture -> null
        }

/** The way out the unsaved-changes question stands in for (ADR-0104 §8). */
enum class DiscardAsk {
    /** Close, the scrim or a swipe: Discard closes the sheet. */
    CLOSE,

    /** Back on a new first's page: Discard returns to the grid. */
    BACK,
}

/**
 * What a sheet shows, made from the overview home last showed. Each holds the child it was opened for, and records with
 * that child whatever home reads meanwhile. The fixed labels ("I did it!", "Survival guide") are read where drawn.
 */
sealed interface SheetCard {
    val id: String
    val childID: UUID
}

/**
 * A quest's sheet, iOS's `QuestDetail`.
 *
 * @property reward the skill the quest grows, never XP (ADR-0055 §7).
 * @property footer "General information. It does not replace a doctor's advice." under a medical tip; else `null`.
 * @property lastJournal the last note or photos left on it with this child.
 * @property dateWindow the days it can be dated: today unless the dad says otherwise (ADR-0147).
 */
data class QuestDetail(
    override val id: String,
    override val childID: UUID,
    val title: LocalizedText,
    val description: LocalizedText,
    val reward: LocalizedText,
    val tip: TipDetail?,
    val footer: LocalizedText?,
    val lastJournal: LastJournal? = null,
    val dateWindow: EntryDateWindow,
) : SheetCard

/** How to do a quest well: a title and numbered steps. */
data class TipDetail(
    val title: LocalizedText,
    val steps: List<LocalizedText>,
)

/**
 * A boss's sheet, iOS's `BossDetail`. Its medical footer is always shown, so it is read where drawn.
 *
 * @property reward the badge.
 * @property recorded "Defeated · badge", or "You were there · badge" for a situational boss (ADR-0079 §2), once
 *   recorded with this child; `null` until then.
 * @property lastJournal the last note or photos left on it with this child.
 * @property dateWindow the days it can be dated, as a quest's.
 */
data class BossDetail(
    override val id: String,
    override val childID: UUID,
    val title: LocalizedText,
    val intro: LocalizedText,
    val guide: List<LocalizedText>,
    val reward: LocalizedText,
    val recorded: LocalizedText?,
    val lastJournal: LastJournal? = null,
    val dateWindow: EntryDateWindow,
) : SheetCard

/**
 * A first's sheet (ADR-0104 §1, §8), iOS's `MomentCapture`: the grid of firsts, then a first's page, in one sheet, so
 * [id] stays for its whole life (ADR-0099 §9). A recorded first opens straight at its page.
 *
 * @property title the child's name: the grid's title, and the label of a new first's Back.
 */
data class MomentCapture(
    override val id: String,
    override val childID: UUID,
    val title: LocalizedText,
    val step: MomentStep,
) : SheetCard

/** Where a first's sheet is. */
sealed interface MomentStep {
    /** The firsts offered at the child's age and not yet captured: no date, no ✓, nothing recorded by a tap. */
    data class Choice(
        val firsts: List<MomentOption>,
    ) : MomentStep

    /** A first's page, new or recorded, with its date as the photos and the dad set it. */
    data class Details(
        val page: MomentPage,
        val date: EntryDateDraft,
    ) : MomentStep {
        constructor(details: MomentDetails) : this(details.page, details.date)
    }
}

/** One first on the grid: "👣" over "First steps". */
data class MomentOption(
    val id: String,
    val emoji: String,
    val title: LocalizedText,
)
