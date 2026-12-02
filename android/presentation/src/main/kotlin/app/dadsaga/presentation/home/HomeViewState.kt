package app.dadsaga.presentation.home

import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildGender
import app.dadsaga.heroart.ChildTrait
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.heroart.HeroItem
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.shared.CompanionStage
import java.util.UUID

/**
 * What home shows (ADR-0098 §4), iOS's `HomeViewState`: plain values, `:heroart`'s enums and [LocalizedText], never a
 * Domain type or a resolved string. The fixed labels ("BOSS", "Legendary moments") are read where they are drawn.
 */
sealed interface HomeViewState {
    /** Home's query is being read: the ground only. */
    data object Loading : HomeViewState

    /** No profile, or the first read failed. */
    data class Failed(
        val message: LocalizedText,
        val retry: LocalizedText,
    ) : HomeViewState

    data class Loaded(
        val content: HomeContent,
    ) : HomeViewState
}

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
    val moments: Moments,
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
    val traits: Set<ChildTrait>,
)

/** One tab of the child picker. */
data class ChildTab(
    val id: UUID,
    val name: LocalizedText,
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

/** One skill's mark: its symbol from the cards, its name, and its growth, from 0 up to, never reaching, 1. */
data class SkillMark(
    val symbol: CardSymbol,
    val name: LocalizedText,
    val growth: Double,
)

/** The symbol of a card or a mark; the screen maps it to a drawable, so the state holds no resource id. */
enum class CardSymbol { CARE, PLAY, PATIENCE, RESILIENCE, BOSS }

enum class CardKind { QUEST, BOSS }

/**
 * A quest or a boss on home, iOS's `CardModel`. A boss's "BOSS" badge is read where it is drawn, from [kind].
 *
 * @property footnote "Done 3 times", or "Defeated · badge" once recorded with this child.
 * @property hint the tip's title, for a quest with a tip.
 * @property skill the skill a quest grows; `null` for a boss.
 */
data class HomeCard(
    val id: String,
    val kind: CardKind,
    val title: LocalizedText,
    val subtitle: LocalizedText,
    val symbol: CardSymbol,
    val footnote: LocalizedText?,
    val hint: LocalizedText?,
    val skill: LocalizedText?,
)

/**
 * The selected child's legendary moments, read-only on home in 2.6a.
 *
 * @property count how many are captured, with no total (ADR-0020 §4).
 * @property cards newest first.
 * @property emptyText shown while nothing is captured.
 */
data class Moments(
    val count: Int,
    val cards: List<MomentCard>,
    val emptyText: LocalizedText,
)

/** A captured first: "👣 First steps" over "5 Mar 2026 · what he wrote". */
data class MomentCard(
    val id: UUID,
    val title: LocalizedText,
    val subtitle: LocalizedText,
)
