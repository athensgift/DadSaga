package app.dadsaga.presentation.film

import app.dadsaga.application.SagaFilm
import app.dadsaga.application.Soundtrack
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.domain.SagaScene
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.bilingual
import java.time.ZoneId

/** What the sheet's choices show now, besides the film they are about. */
internal data class SagaFilmChoices(
    val format: SagaFilmFormat,
    val showsDates: Boolean,
    val music: Soundtrack,
    val isListening: Boolean,
    val notice: LocalizedText?,
)

/** Builds the choices the sheet shows (ADR-0037 §4, ADR-0041 §5, ADR-0046 §2), iOS's `SagaFilmSetupBuilder`. */
internal class SagaFilmSetupBuilder(
    zone: ZoneId,
) {
    private val texts = SagaFilmTexts(zone)

    fun setup(
        film: SagaFilm,
        choices: SagaFilmChoices,
    ): SagaFilmSetup {
        val children = film.profile.children
        val hasSomething = film.hasSomethingToShow
        return SagaFilmSetup(
            childLabel = Strings.child,
            periodLabel = Strings.period,
            formatLabel = Strings.format,
            note = KEEPING_NOTE,
            children = if (children.size > 1) children.map { SagaFilmChildChoice(it.id, it.name) } else emptyList(),
            selectedChildID = film.child.id,
            periods =
                film.choosablePeriods.map { period ->
                    SagaFilmPeriodChoice(period.choiceID, texts.periodTitle(period, film.catalog))
                },
            selectedPeriodID = film.period.choiceID,
            formats = FORMATS,
            selectedFormat = choices.format,
            music = music(film, choices),
            datesLabel = Strings.datesInTheFilm,
            datesNote = Strings.datesInFilmExplainer,
            showsDates = choices.showsDates,
            notice = choices.notice,
            makeTitle =
                when {
                    !hasSomething -> null
                    choices.notice == null -> Strings.makeTheFilm
                    else -> Strings.makeItAgain
                },
            emptyMessage = if (hasSomething) null else Strings.filmEmpty,
        )
    }

    private fun music(
        film: SagaFilm,
        choices: SagaFilmChoices,
    ) = SagaFilmMusicSetup(
        label = Strings.music,
        choices = film.soundtracks.map { SagaFilmMusicChoice(it.id, it.title.bilingual(), it.mood.bilingual()) },
        selectedID = choices.music.id,
        isPlaying = choices.isListening,
        actionTitle = if (choices.isListening) Strings.stopTheMusic else Strings.listenToTheMusic,
    )

    companion object {
        /** Also on the made film: Android's own words, as iOS's name the iPhone and Photos. */
        val KEEPING_NOTE: LocalizedText = Strings.filmKeepingNote

        private val FORMATS =
            listOf(
                SagaFilmFormatChoice(SagaFilmFormat.VERTICAL, Strings.vertical, R.drawable.symbol_crop_portrait),
                SagaFilmFormatChoice(SagaFilmFormat.WIDE, Strings.wide, R.drawable.symbol_crop_landscape),
            )
    }
}

/**
 * The periods on offer, and the film's own if it is not one of them (one with nothing in it), so the choice shown is
 * always in the list.
 */
internal val SagaFilm.choosablePeriods: List<SagaPeriod>
    get() {
        if (period in availablePeriods) return availablePeriods
        return availablePeriods.filter { it != SagaPeriod.Everything } + period +
            availablePeriods.filter { it == SagaPeriod.Everything }
    }

/** A film needs a scene of its own or something for its credits: an opening and credits alone say nothing. */
internal val SagaFilm.hasSomethingToShow: Boolean
    get() =
        storyboard.scenes.any { scene ->
            when (val kind = scene.kind) {
                is SagaScene.Kind.Entry, is SagaScene.Kind.Photo -> true
                is SagaScene.Kind.Credits -> kind.credits.questsDone > 0 || kind.credits.bossesBeaten > 0
                SagaScene.Kind.Opening, is SagaScene.Kind.Chapter -> false
            }
        }

/** Stable for a period, so a choice survives a reload: "year-2", "world-w2-plains", "everything". */
internal val SagaPeriod.choiceID: String
    get() =
        when (this) {
            is SagaPeriod.Year -> "year-$number"
            is SagaPeriod.World -> "world-$id"
            SagaPeriod.Everything -> "everything"
        }
