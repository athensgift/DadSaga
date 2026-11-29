package app.dadsaga.application

import app.dadsaga.domain.ContentCatalog

/** Loads all game content (worlds, quests, bosses, firsts). */
fun interface LoadContentCatalogUseCase {
    suspend fun execute(): ContentCatalog
}

class DefaultLoadContentCatalogUseCase(
    private val repository: ContentRepository,
) : LoadContentCatalogUseCase {
    override suspend fun execute(): ContentCatalog = repository.fetchCatalog()
}
