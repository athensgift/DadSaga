package app.dadsaga.presentation.home

import app.dadsaga.application.HomeOverview
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.film.SagaFilmRequest
import app.dadsaga.presentation.film.SagaFilmTexts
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

/** iOS's `HomeViewModel+SagaOffer`: the offer for the occasion home's query found. */
internal object HomeSagaOffer {
    /** The offer for [overview]'s occasion, unless the dad has just answered it ([answered]). */
    fun make(
        overview: HomeOverview,
        answered: Set<String>,
        zone: ZoneId,
    ): SagaFilmOffer? {
        val occasion = overview.sagaOffer?.takeUnless { it.id in answered } ?: return null
        val child = overview.profile.children.firstOrNull { it.id == occasion.childID } ?: return null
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
