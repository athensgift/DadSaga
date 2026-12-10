package app.dadsaga.widget

import app.dadsaga.application.GetWeeklyHighlightsUseCase
import kotlinx.coroutines.CancellationException
import java.time.Duration
import java.time.Instant

/**
 * Reads what one widget shows (ADR-0114 §7), iOS's `HomeWidgetProvider`. It only reads. The photo is asked for whatever
 * the widget's size: both layouts travel to the launcher together, and a resize wakes no one.
 */
class HomeWidgetSource(
    private val getHighlights: GetWeeklyHighlightsUseCase,
    private val presenter: HomeWidgetPresenter,
    private val now: () -> Instant = Instant::now,
) {
    /** @property retryAt when to read again after a read that failed; `null` after a good one. */
    data class Loaded(
        val content: HomeWidgetContent,
        val retryAt: Instant?,
    )

    // A broad catch, as iOS's: whatever the read throws, the widget shows its message and reads again in an hour.
    // Nothing is logged: the saga is the dad's data.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    suspend fun load(choice: WidgetChoice): Loaded {
        val date = now()
        return try {
            val photoSize = HomeWidgetPresenter.PHOTO_MAX_PIXEL_SIZE.takeIf { choice.showsPhoto }
            Loaded(presenter.content(getHighlights.execute(choice.childID, date, photoSize), choice.showsPhoto), null)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Loaded(presenter.content(null, showsPhoto = false), retryAt = date.plus(RETRY_AFTER))
        }
    }

    private companion object {
        val RETRY_AFTER: Duration = Duration.ofHours(1)
    }
}
