package app.dadsaga.application

import app.dadsaga.domain.BossFight
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadProgress
import app.dadsaga.domain.DadStanding
import app.dadsaga.domain.FamilyFacts
import app.dadsaga.domain.FamilyMoments
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.GearRules
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.Quest
import app.dadsaga.domain.SagaOccasion
import app.dadsaga.domain.SagaOccasions
import app.dadsaga.domain.SkillGrowth
import app.dadsaga.domain.UnlockRules
import app.dadsaga.domain.World
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * Everything home shows for one child: the family, the child's adventure, which world's quests and bosses are on
 * screen, and what the hero wears. Home's one query: the presenter only turns it into what the screen displays.
 *
 * Its constructor is the Swift core's initializer: building one runs the app's rules, so a view model's test gets them
 * too (ADR-0028 §1).
 *
 * @param worldID a world the dad chose on the map, any of the catalog's; ignored if the catalog has none.
 */
@Suppress("LongParameterList")
class HomeOverview(
    val profile: PlayerProfile,
    /** The child home is about. */
    val child: Child,
    val catalog: ContentCatalog,
    val adventure: Adventure,
    /** The dad's own progress: his XP, skills, cards, bosses and map (ADR-0065 §3.1). */
    val progress: DadProgress,
    /** The firsts the family captured, whoever captured them (ADR-0065 §3.3). */
    val moments: FamilyMoments,
    kept: KeptStanding,
    outfit: Outfit,
    worldID: String?,
    /**
     * The one film to offer the family today, if the dad hasn't answered it (ADR-0037 §5). It can be about a child
     * other than the one home shows.
     */
    val sagaOffer: SagaOccasion?,
    /** The day home is read on, in the phone's time zone: every child's age is counted to it. */
    val today: CalendarDay,
) {
    /** The world whose quests and bosses are shown: any world the dad chose on the map, or the current one. */
    val shownWorld: World? = worldID?.let(catalog::world) ?: adventure.currentWorld

    /**
     * The shown world's quests offered to this child and family, evergreen ones from earlier worlds included
     * (ADR-0020, ADR-0053).
     */
    val quests: List<Quest> =
        shownWorld?.let { UnlockRules.quests(it, catalog, adventure.age, adventure.family) } ?: emptyList()

    private val offeredBosses: List<BossFight> =
        shownWorld?.let { UnlockRules.bosses(it, catalog, adventure.age, adventure.family) } ?: emptyList()

    /**
     * The shown world's bosses offered to this child and family, evergreen ones included, without the situational
     * ones.
     */
    val bosses: List<BossFight> = offeredBosses.filterNot { it.isSituational }

    /** The shown world's bosses for when life changes: home keeps them in one closed row (ADR-0053 §5). */
    val situationalBosses: List<BossFight> = offeredBosses.filter { it.isSituational }

    /** The dad's title, the gear he has and a title card not closed yet (ADR-0055). */
    val standing: DadStanding = DadStanding.of(progress, catalog, kept)

    /** What the hero wears, one item per skill at most. */
    val equippedGear: List<GearItem> = GearRules.equipped(standing.gear, outfit)

    /**
     * How much each of the four skills has grown, in `Skill.entries` order (ADR-0059 §2). From the entries alone: an
     * undo or a deletion takes back what its card gave.
     */
    val skills: List<SkillGrowth> = SkillGrowth.all(progress, catalog)

    /** Who the cards are for in this family. */
    val family: FamilyFacts get() = adventure.family

    val isShowingCurrentWorld: Boolean get() = shownWorld?.id == adventure.currentWorld?.id

    /** The shown world lies ahead of the child: it offers all its cards, whatever their ages (ADR-0061 §3). */
    val isShowingWorldAhead: Boolean get() = shownWorld?.let { UnlockRules.isAhead(it, adventure.age) } ?: false

    val defeatedBossIDs: Set<String> get() = progress.defeatedBossIDs(child.id)
}

fun interface GetHomeOverviewUseCase {
    /**
     * [childID] falls back to the first child when it is `null` or no longer in the family, and then a [worldID]
     * chosen for the child who left is ignored. [worldID] falls back to the child's current world. `null` while there
     * is no family.
     */
    suspend fun execute(
        childID: UUID?,
        worldID: String?,
        date: Instant,
    ): HomeOverview?
}

/**
 * Reads once, one read after another in the order the Swift core awaits them: the profile first, so with no family
 * nothing else is read (ADR-0087 §7).
 *
 * @param timeZone read on every call, so a zone changed while the app runs is the one home's day is in.
 */
class DefaultGetHomeOverviewUseCase(
    private val contentRepository: ContentRepository,
    private val profileRepository: ProfileRepository,
    private val progressRepository: ProgressRepository,
    private val outfitRepository: OutfitRepository,
    private val standingRepository: StandingRepository,
    private val sagaOfferRepository: SagaOfferRepository,
    private val timeZone: () -> ZoneId = ZoneId::systemDefault,
) : GetHomeOverviewUseCase {
    override suspend fun execute(
        childID: UUID?,
        worldID: String?,
        date: Instant,
    ): HomeOverview? {
        val profile = profileRepository.fetchProfile()
        val child = profile?.child(childID) ?: return null
        val catalog = contentRepository.fetchCatalog()
        val events = progressRepository.fetchEvents()
        val kept = standingRepository.fetchKept()
        val outfit = outfitRepository.fetchOutfit()
        val answered = sagaOfferRepository.answeredOccasionIDs()
        val zone = timeZone()
        val today = CalendarDay.of(date, zone)
        return HomeOverview(
            profile = profile,
            child = child,
            catalog = catalog,
            adventure = Adventure.of(child, FamilyFacts.of(profile, child), catalog, today),
            progress = DadProgress.of(profile, events, catalog),
            moments = FamilyMoments(events, catalog),
            kept = kept,
            outfit = outfit,
            // A world chosen for a child no longer in the family is not this child's choice: the current world shows.
            worldID = worldID.takeIf { childID == null || childID == child.id },
            sagaOffer = SagaOccasions.latestForFamily(profile.children, events, catalog, date, zone, answered),
            today = today,
        )
    }
}
