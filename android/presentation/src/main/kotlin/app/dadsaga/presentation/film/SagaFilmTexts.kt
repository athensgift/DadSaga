package app.dadsaga.presentation.film

import app.dadsaga.application.SagaFilm
import app.dadsaga.application.Soundtrack
import app.dadsaga.application.SoundtrackLicence
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DateInterval
import app.dadsaga.domain.SagaCredits
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.domain.hero
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.bilingual
import java.time.Instant
import java.time.ZoneId

/**
 * The saga film's own words (ADR-0027), iOS's `SagaFilmTexts`: the name of a period, its dates and the credits.
 * Content titles come from the JSON (ADR-0005), and names stay exactly as the dad typed them. Days are chosen in
 * [zone], the sheet's (ADR-0041 §3), and written in the film's language where the cards are drawn.
 */
internal class SagaFilmTexts(
    private val zone: ZoneId,
) {
    /** The day something happened: "March 12, 2026", «12 Μαρτίου 2026». */
    fun day(date: Instant): LocalizedText = LocalizedText.LongDay(date.atZone(zone).toLocalDate())

    /** The months a film covers: "March 2025 – March 2026", "March – November 2026", or one month once. */
    fun span(span: DateInterval): LocalizedText = LocalizedText.MonthSpan(span.start, span.end, zone)

    /** "Year 2", the world's title, or "The whole saga". */
    fun periodTitle(film: SagaFilm): LocalizedText = periodTitle(film.period, film.catalog)

    /** "Year 2", the world's title, or "The whole saga": also for a period the sheet offers, or home's offer. */
    fun periodTitle(
        period: SagaPeriod,
        catalog: ContentCatalog,
    ): LocalizedText =
        when (period) {
            is SagaPeriod.Year -> {
                Strings.year(period.number)
            }

            is SagaPeriod.World -> {
                catalog
                    .world(period.id)
                    ?.title
                    ?.bilingual() ?: Strings.theWholeSaga
            }

            SagaPeriod.Everything -> {
                Strings.theWholeSaga
            }
        }

    fun chapterHeading(number: Int): LocalizedText = Strings.chapter(number)

    /**
     * Roles, and only what the dad did in the period: a count of zero is left out, and with it the whole line when
     * there is nothing to count (ADR-0006). The music is the track chosen, its title in the film's language
     * (ADR-0046 §5).
     */
    fun credits(
        credits: SagaCredits,
        film: SagaFilm,
        music: Soundtrack,
    ): SagaFilmCard.Credits {
        val hero = film.catalog.hero(film.profile)
        val done =
            listOfNotNull(
                credits.questsDone.takeIf { it > 0 }?.let(Strings::questsCount),
                credits.bossesBeaten.takeIf { it > 0 }?.let(Strings::bossesCount),
            )
        val musicCredit =
            listOfNotNull(
                music.title.bilingual(),
                LocalizedText.Verbatim(music.artist),
                Strings.publicDomainCc0.takeIf { music.licence == SoundtrackLicence.CC0 },
            )
        return SagaFilmCard.Credits(
            lines =
                listOfNotNull(
                    SagaFilmCreditLine(Strings.starring, LocalizedText.Verbatim(film.child.name)),
                    SagaFilmCreditLine(Strings.theHero, hero?.title?.bilingual() ?: Strings.hero),
                    // The dad's title then, in the film's language (ADR-0055 §9).
                    film.title?.let { SagaFilmCreditLine(Strings.title, it.name.bilingual()) },
                    done.takeIf { it.isNotEmpty() }?.let {
                        SagaFilmCreditLine(Strings.together, LocalizedText.Joined(it, CREDIT_SEPARATOR))
                    },
                    SagaFilmCreditLine(Strings.music, LocalizedText.Joined(musicCredit, CREDIT_SEPARATOR)),
                ),
            signature = Strings.madeWithDadsaga,
        )
    }

    private companion object {
        const val CREDIT_SEPARATOR = " · "
    }
}
