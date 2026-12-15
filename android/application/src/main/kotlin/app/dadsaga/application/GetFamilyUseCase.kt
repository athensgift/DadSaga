package app.dadsaga.application

import app.dadsaga.domain.LookOption
import app.dadsaga.domain.LookPart
import app.dadsaga.domain.PlayerProfile

/** What "My family" shows: the profile with its children, and the options of a child's look. */
data class FamilyOverview(
    val profile: PlayerProfile,
    /** The names of a child's look options, each part's in the order its menu shows them (ADR-0131 §3). */
    val childLookOptions: List<LookOption>,
)

/** The family page's one query (ADR-0028, ADR-0131 §8). `null` before onboarding. */
fun interface GetFamilyUseCase {
    suspend fun execute(): FamilyOverview?
}

class DefaultGetFamilyUseCase(
    private val contentRepository: ContentRepository,
    private val profileRepository: ProfileRepository,
) : GetFamilyUseCase {
    /** The profile first, as [DefaultGetHeroChoiceUseCase]: before onboarding the content is never asked for. */
    override suspend fun execute(): FamilyOverview? {
        val profile = profileRepository.fetchProfile() ?: return null
        val options = contentRepository.fetchCatalog().lookOptions
        return FamilyOverview(profile, options.filter { it.part is LookPart.Child })
    }
}
