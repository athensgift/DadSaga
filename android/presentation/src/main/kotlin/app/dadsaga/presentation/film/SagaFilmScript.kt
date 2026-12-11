package app.dadsaga.presentation.film

import app.dadsaga.application.Soundtrack
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.home.Companion
import app.dadsaga.presentation.home.HomeHero

/** The shape of a saga film: vertical for phones and stories, wide for a television or a computer. */
enum class SagaFilmFormat(
    /** Width over height, as the film is written (9:16 or 16:9): the player's shape before the file is read. */
    val aspectRatio: Float,
) {
    VERTICAL(SHORT_SIDE / LONG_SIDE),
    WIDE(LONG_SIDE / SHORT_SIDE),
}

/** A film's sides in the ratio it is written in, 9 by 16. */
private const val SHORT_SIDE = 9f
private const val LONG_SIDE = 16f

/**
 * Everything the renderer needs to draw a film, as display values (ADR-0036 §5), iOS's `SagaFilmScript`: scenes oldest
 * first, each with its length and its card. Its words are [LocalizedText], resolved when the cards are drawn, in the
 * language the film is made in.
 */
data class SagaFilmScript(
    val format: SagaFilmFormat,
    /** Photos stay still; scenes still fade (ADR-0037 §3). */
    val reduceMotion: Boolean,
    val scenes: List<SagaFilmScene>,
    /** The track chosen; the renderer opens it. */
    val music: Soundtrack,
    /** The film's file name without its extension, e.g. "Άννα – DadSaga". Safe as one path component. */
    val title: String,
)

data class SagaFilmScene(
    val seconds: Double,
    val card: SagaFilmCard,
)

/**
 * What one scene shows. No ages and no XP on any of them (ADR-0037 §2, ADR-0006). Dates, already chosen, only on the
 * opening, a first and a boss, and only while the film's dates switch is on (ADR-0041); `null` otherwise.
 */
sealed interface SagaFilmCard {
    /** The photo the card is drawn over, if any. */
    val photoID: String? get() = null

    /** A photo alone: nothing is drawn over it. Domain's `SagaScene.showsPhotoAlone` says the same of the scene. */
    val isPhotoAlone: Boolean get() = this is Photo

    data class Opening(
        val name: LocalizedText,
        val period: LocalizedText,
        val dates: LocalizedText?,
        val family: SagaFilmFamily,
    ) : SagaFilmCard

    data class Chapter(
        val heading: LocalizedText,
        val title: LocalizedText,
        val tagline: LocalizedText,
    ) : SagaFilmCard

    /** A first: its words, over its cover if it has photos. */
    data class First(
        val emoji: String,
        val title: LocalizedText,
        val date: LocalizedText?,
        val note: String?,
        override val photoID: String?,
    ) : SagaFilmCard

    /** A boss: its badge and title, over its cover if it has photos. */
    data class Boss(
        val badge: LocalizedText,
        val title: LocalizedText,
        val date: LocalizedText?,
        override val photoID: String?,
    ) : SagaFilmCard

    /** A photo on its own, without words: a quest's cover, or one of an entry's further photos (ADR-0042 §6). */
    data class Photo(
        override val photoID: String,
    ) : SagaFilmCard

    data class Credits(
        val lines: List<SagaFilmCreditLine>,
        /** "Made with DadSaga". */
        val signature: LocalizedText,
    ) : SagaFilmCard
}

/**
 * The hero and the child as they were at the end of the film's period, drawn as on home: the dad as he looks now, since
 * the film keeps no history of his look (ADR-0044 §7).
 */
data class SagaFilmFamily(
    val hero: HomeHero,
    val child: Companion,
)

data class SagaFilmCreditLine(
    /** e.g. "Starring". */
    val role: LocalizedText,
    val name: LocalizedText,
)
