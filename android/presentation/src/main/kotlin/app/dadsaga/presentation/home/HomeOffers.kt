package app.dadsaga.presentation.home

import app.dadsaga.application.AnswerSagaOfferUseCase
import app.dadsaga.application.HomeOverview
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.film.SagaFilmOpening
import app.dadsaga.presentation.film.SagaFilmRequest
import app.dadsaga.presentation.film.SagaFilmTexts
import app.dadsaga.presentation.reminder.ReminderUseCases
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * The one calm offer of a saga film on home, for a birthday or a world the child has grown out of (ADR-0036 §7,
 * ADR-0037 §5), iOS's `SagaFilmOffer`. No word about time, no count and no badge: it shows until the dad answers it or
 * it quietly goes (ADR-0006).
 *
 * @property childLine whose film and of what, e.g. "Άννα · Year 2".
 * @property occasionID the occasion the answer is remembered for.
 * @property request the film "Make the film" opens.
 */
data class SagaFilmOffer(
    val title: LocalizedText,
    val childLine: LocalizedText,
    val message: LocalizedText,
    val accept: LocalizedText,
    val decline: LocalizedText,
    val occasionID: String,
    val request: SagaFilmRequest,
)

/**
 * Home's two offers, the film's and the weekly reminder's, and the answers given in this run, so a read while an answer
 * is saved can't bring a card back (iOS's `sagaOffer`, `reminderOffer` and their answers). One card at a time: both
 * wait behind a title's (ADR-0055 §6), the reminder's behind the film's (ADR-0123 §9). Used on the main thread, as
 * home's view model is.
 */
internal class HomeOffers(
    private val answerSagaOffer: AnswerSagaOfferUseCase,
    private val openFilm: SagaFilmOpening,
    private val reminder: ReminderUseCases,
) {
    private val answeredFilms = mutableSetOf<String>()
    private var film: SagaFilmOffer? = null
    private var reminderOffer: ReminderOffer? = null
    private var reminderAnswered = false

    /** The reminder's offer for [overview], read as home reads, before it knows whether the read still counts. */
    suspend fun readReminder(overview: HomeOverview): ReminderOffer? =
        HomeContentMaker.readReminderOffer(overview, reminder, reminderAnswered)

    /** What a read that counts brought, but for what was answered meanwhile. */
    fun keep(
        overview: HomeOverview,
        reminderRead: ReminderOffer?,
        zone: ZoneId,
    ) {
        film = HomeSagaOffer.make(overview, answeredFilms, zone)
        reminderOffer = reminderRead.takeUnless { reminderAnswered }
    }

    /** [loaded] with the one offer it may show. */
    fun shown(loaded: HomeViewState.Loaded): HomeViewState.Loaded {
        val film = film.takeIf { loaded.titleCard == null }
        val reminder = reminderOffer.takeIf { loaded.titleCard == null && film == null }
        return loaded.copy(sagaOffer = film, reminderOffer = reminder)
    }

    /** A title card an Undo took down may have taken the reminder's reason with it: the next read brings it back. */
    fun dropReminder() {
        reminderOffer = null
    }

    /**
     * iOS's `answerSagaOffer`: either answer takes the card down for good, at once (ADR-0006); "Make the film" opens
     * that child's film of that period; the answer is remembered in [scope]. The reminder's offer waits for the next
     * read, never in its place at once. `false` when there is no offer.
     */
    fun answerFilm(
        accept: Boolean,
        scope: CoroutineScope,
    ): Boolean {
        val offer = film ?: return false
        answeredFilms += offer.occasionID
        film = null
        reminderOffer = null
        if (accept) openFilm.open(offer.request)
        scope.launch { answerSagaOffer.execute(offer.occasionID) }
        return true
    }

    /** The reminder's offer answered: gone for good. `false` when there is none. */
    fun answerReminder(): Boolean {
        if (reminderOffer == null) return false
        reminderAnswered = true
        reminderOffer = null
        return true
    }
}

/** iOS's `HomeViewModel+SagaOffer`: the offer for the occasion home's query found. */
internal object HomeSagaOffer {
    /** The offer for [overview]'s occasion, unless the dad has just answered it ([answered]). */
    fun make(
        overview: HomeOverview,
        answered: Set<String>,
        zone: ZoneId,
    ): SagaFilmOffer? {
        val occasion = overview.sagaOffer?.takeUnless { it.id in answered }
        val child = overview.profile.children.firstOrNull { it.id == occasion?.childID }
        if (occasion == null || child == null) return null
        val period = SagaFilmTexts(zone).periodTitle(occasion.period, overview.catalog)
        return SagaFilmOffer(
            title = Strings.aShortFilm,
            childLine = LocalizedText.Joined(listOf(LocalizedText.Verbatim(child.name), period), " · "),
            // Android's own words: iOS's name the iPhone.
            message = Strings.filmOfferMessage,
            accept = Strings.makeTheFilm,
            decline = Strings.notNow,
            occasionID = occasion.id,
            request = SagaFilmRequest(childID = child.id, period = occasion.period),
        )
    }
}
