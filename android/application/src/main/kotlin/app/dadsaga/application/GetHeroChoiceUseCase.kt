package app.dadsaga.application

import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.DadAppearanceOption
import app.dadsaga.domain.HeroClass
import app.dadsaga.domain.SkinTone
import app.dadsaga.domain.hero

/** What the "Your hero" page shows: every class, every look option, and the dad's current choice. */
data class HeroChoice(
    val heroClasses: List<HeroClass>,
    val heroClassID: String,
    val skinTone: SkinTone,
    val appearance: DadAppearance,
    /** The names of the look options, in the order the menus show them (ADR-0044). */
    val appearanceOptions: List<DadAppearanceOption>,
)

/** The hero page's one query (ADR-0028). `null` before onboarding. */
fun interface GetHeroChoiceUseCase {
    suspend fun execute(): HeroChoice?
}

class DefaultGetHeroChoiceUseCase(
    private val contentRepository: ContentRepository,
    private val profileRepository: ProfileRepository,
) : GetHeroChoiceUseCase {
    /** The profile first, as the Swift core awaits it: before onboarding the content is never asked for. */
    override suspend fun execute(): HeroChoice? {
        val profile = profileRepository.fetchProfile() ?: return null
        val catalog = contentRepository.fetchCatalog()
        return HeroChoice(
            heroClasses = catalog.heroClasses,
            // A hero the content no longer has shows as the first one, and is replaced only if the dad picks another.
            heroClassID = catalog.hero(profile)?.id ?: profile.heroClassID,
            skinTone = profile.dadSkinTone,
            appearance = profile.dadAppearance,
            appearanceOptions = catalog.appearanceOptions,
        )
    }
}
