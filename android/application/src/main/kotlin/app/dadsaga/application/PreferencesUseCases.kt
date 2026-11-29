package app.dadsaga.application

import app.dadsaga.domain.Preferences

/** The dad's light/dark choice and haptics (ADR-0030). */
fun interface GetPreferencesUseCase {
    suspend fun execute(): Preferences
}

fun interface SavePreferencesUseCase {
    suspend fun execute(preferences: Preferences)
}

class DefaultGetPreferencesUseCase(
    private val repository: PreferencesRepository,
) : GetPreferencesUseCase {
    override suspend fun execute(): Preferences = repository.fetch()
}

class DefaultSavePreferencesUseCase(
    private val repository: PreferencesRepository,
) : SavePreferencesUseCase {
    override suspend fun execute(preferences: Preferences) = repository.save(preferences)
}
