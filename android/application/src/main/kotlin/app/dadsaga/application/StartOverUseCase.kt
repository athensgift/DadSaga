package app.dadsaga.application

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Deletes the whole saga (profile, progress, wardrobe and photos; the weekly reminder with its notes; the film answers
 * from 4.1b) so the app starts again from onboarding. Only the dad's own choice in Settings runs it
 * (ADR-0030).
 */
fun interface StartOverUseCase {
    /** @param date the day the weekly reminder is renewed from. */
    suspend fun execute(date: Instant)
}

/** The film's answers (4.1b) join the constructor in the Swift core's order, after [reminderSettings]. */
class DefaultStartOverUseCase(
    private val wholeSaga: WholeSagaRepository,
    private val photoStore: PhotoStore,
    private val reminderSettings: ReminderSettingsRepository,
    private val renewReminders: RenewWeeklyRemindersUseCase,
    private val copies: SagaCopyFiles,
) : StartOverUseCase {
    /**
     * The store goes first, in one write. If it fails nothing else is touched, so the saga is still whole. Once it has
     * started, the rest follows, cancelled or not (ADR-0087 §4): the reminder's settings, then the reminder renewed,
     * which finds it off so what is waiting goes too, then the photos, then the copy made in the cache, which holds the
     * whole saga with its photos (ADR-0109 §7). The dad's preferences and language stay (ADR-0030 §3).
     */
    override suspend fun execute(date: Instant) {
        withContext(NonCancellable) {
            wholeSaga.eraseAll()
            reminderSettings.deleteAll()
            // 4.1b: the film's answers go here, which were about the saga that is gone (ADR-0036 §7).
            renewReminders.execute(date)
            photoStore.deleteAll()
            copies.discardTemporaryFiles()
        }
    }
}
