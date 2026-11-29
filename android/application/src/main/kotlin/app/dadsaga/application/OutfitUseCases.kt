package app.dadsaga.application

import app.dadsaga.domain.DadProgress
import app.dadsaga.domain.DadStanding
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.GearRules
import app.dadsaga.domain.HeroClass
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.Skill
import app.dadsaga.domain.hero

/**
 * The hero's wardrobe: the family's dad, the gear he has, his progress and what he chose to wear. Only what he has:
 * an item not earned yet would tell him what the next title brings (ADR-0055 §8). A data class, so the screen can
 * `copy(outfit = …)` as the Swift core's `var outfit` lets it.
 */
data class Wardrobe(
    val profile: PlayerProfile?,
    /** The dad's hero class, if the content still has it. */
    val hero: HeroClass?,
    /** Every item he has, by slot, the best last in each. */
    val earned: List<GearItem>,
    val progress: DadProgress,
    val outfit: Outfit,
) {
    /** What the hero wears with the current choices. */
    val equipped: List<GearItem> get() = GearRules.equipped(earned, outfit)

    fun isEarned(
        itemID: String,
        skill: Skill,
    ): Boolean = earned.any { it.has(itemID) && it.skill == skill }
}

fun interface GetWardrobeUseCase {
    suspend fun execute(): Wardrobe
}

class DefaultGetWardrobeUseCase(
    private val contentRepository: ContentRepository,
    private val profileRepository: ProfileRepository,
    private val progressRepository: ProgressRepository,
    private val outfitRepository: OutfitRepository,
    private val standingRepository: StandingRepository,
) : GetWardrobeUseCase {
    /** Reads in the Swift core's order: the content, the profile, the entries, the kept standing, the outfit. */
    override suspend fun execute(): Wardrobe {
        val catalog = contentRepository.fetchCatalog()
        val profile = profileRepository.fetchProfile()
        val events = progressRepository.fetchEvents()
        val progress = profile?.let { DadProgress.of(it, events, catalog) } ?: DadProgress.NONE
        val kept = standingRepository.fetchKept()
        return Wardrobe(
            profile = profile,
            hero = profile?.let(catalog::hero),
            earned = DadStanding.of(progress, catalog, kept).gear,
            progress = progress,
            outfit = outfitRepository.fetchOutfit(),
        )
    }
}

/** Why the hero can't wear an item (the Swift core's `OutfitError`). */
sealed interface OutfitError {
    /** The item is not in the game, belongs to another slot, or the dad has not earned it yet. */
    data class NotEarned(
        val itemID: String,
    ) : OutfitError
}

/** What [SetOutfitChoiceUseCase] throws for an [OutfitError]: the error as a value that compares. */
class OutfitException(
    val error: OutfitError,
) : Exception(error.toString())

/** Changes what the hero wears in one slot. Only an earned item of that slot can be worn. */
fun interface SetOutfitChoiceUseCase {
    suspend fun execute(
        skill: Skill,
        choice: OutfitChoice,
    ): Outfit
}

class DefaultSetOutfitChoiceUseCase(
    private val contentRepository: ContentRepository,
    private val profileRepository: ProfileRepository,
    private val progressRepository: ProgressRepository,
    private val outfitRepository: OutfitRepository,
    private val standingRepository: StandingRepository,
) : SetOutfitChoiceUseCase {
    /** An item is asked for by its current id, as the Swift core compares it: the wardrobe offers only those. */
    override suspend fun execute(
        skill: Skill,
        choice: OutfitChoice,
    ): Outfit {
        if (choice is OutfitChoice.Item) {
            val catalog = contentRepository.fetchCatalog()
            val events = progressRepository.fetchEvents()
            val progress =
                profileRepository.fetchProfile()?.let { DadProgress.of(it, events, catalog) } ?: DadProgress.NONE
            val earned = DadStanding.of(progress, catalog, standingRepository.fetchKept()).gear
            if (earned.none { it.id == choice.id && it.skill == skill }) {
                throw OutfitException(OutfitError.NotEarned(choice.id))
            }
        }
        return outfitRepository.setChoice(choice, skill)
    }
}
