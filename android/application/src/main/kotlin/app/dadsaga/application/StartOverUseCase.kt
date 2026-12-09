package app.dadsaga.application

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Deletes the whole saga (profile, progress, wardrobe and photos; the weekly reminder with its notes from 3.1a, the
 * film answers from 4.1b) so the app starts again from onboarding. Only the dad's own choice in Settings runs it
 * (ADR-0030).
 */
fun interface StartOverUseCase {
    /** @param date the day the weekly reminder is renewed from (3.1a); taken now so callers never change. */
    suspend fun execute(date: Instant)
}

/** The weekly reminder (3.1a) and the film's answers (4.1b) join the constructor in the Swift core's order. */
class DefaultStartOverUseCase(
    private val wholeSaga: WholeSagaRepository,
    private val photoStore: PhotoStore,
    private val copies: SagaCopyFiles,
) : StartOverUseCase {
    /**
     * The store goes first, in one write. If it fails nothing else is touched, so the saga is still whole. Once it has
     * started, the rest follows, cancelled or not (ADR-0087 §4): the photos, then the copy made in the cache, which
     * holds the whole saga with its photos (ADR-0109 §7). The dad's preferences and language stay (ADR-0030 §3).
     */
    override suspend fun execute(date: Instant) {
        withContext(NonCancellable) {
            wholeSaga.eraseAll()
            // 3.1a: the reminder's settings are deleted here. 4.1b: then the film's answers, which were about the saga
            // that is gone (ADR-0036 §7). 3.1a: then the reminder is renewed from `date`, found off.
            photoStore.deleteAll()
            copies.discardTemporaryFiles()
        }
    }
}
