package app.dadsaga.data

import app.dadsaga.application.ContentRepository
import app.dadsaga.domain.ContentCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The catalog bundled with the app, loaded on first use and kept, as the Swift core's `BundledContentRepository` does
 * (ADR-0096 §1). Calls at the same time load it once; a load that throws isn't kept, so the next call loads again.
 */
class BundledContentRepository internal constructor(
    private val load: () -> ContentCatalog,
) : ContentRepository {
    constructor() : this({ BundledContentLoader.load() })

    private val lock = Mutex()

    @Volatile
    private var catalog: ContentCatalog? = null

    override suspend fun fetchCatalog(): ContentCatalog =
        catalog ?: lock.withLock {
            catalog ?: withContext(Dispatchers.IO) { load() }.also { catalog = it }
        }
}
