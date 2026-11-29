package app.dadsaga.application

import app.dadsaga.domain.PlayerProfile

/** The stored player profile, or `null` if onboarding has not happened yet. */
fun interface GetProfileUseCase {
    suspend fun execute(): PlayerProfile?
}

class DefaultGetProfileUseCase(
    private val repository: ProfileRepository,
) : GetProfileUseCase {
    override suspend fun execute(): PlayerProfile? = repository.fetchProfile()
}
