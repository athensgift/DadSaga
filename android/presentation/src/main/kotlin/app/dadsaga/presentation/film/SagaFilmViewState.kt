package app.dadsaga.presentation.film

import androidx.annotation.DrawableRes
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.localization.LocalizedText
import java.io.File
import java.util.UUID

/** Which film the sheet opens on (iOS's `SagaFilmRequest`): `null` for the first child, and the day's period. */
data class SagaFilmRequest(
    val childID: UUID? = null,
    val period: SagaPeriod? = null,
)

/** Display-ready state for the film sheet (ADR-0037 §4, ADR-0123 §2), iOS's `SagaFilmViewState`. Plain values only. */
sealed interface SagaFilmViewState {
    data object Loading : SagaFilmViewState

    /** The film can't be read or has no music; the action loads again. */
    data class Unavailable(
        val notice: SagaFilmNotice,
    ) : SagaFilmViewState

    /** The dad is choosing. */
    data class Ready(
        val setup: SagaFilmSetup,
    ) : SagaFilmViewState

    data class Making(
        val making: SagaFilmMaking,
    ) : SagaFilmViewState

    data class Made(
        val made: SagaFilmMade,
    ) : SagaFilmViewState
}

data class SagaFilmNotice(
    val message: LocalizedText,
    val actionTitle: LocalizedText,
)

data class SagaFilmChildChoice(
    val id: UUID,
    val name: String,
)

data class SagaFilmPeriodChoice(
    /** e.g. "year-2", "world-w2-plains", "everything". */
    val id: String,
    val title: LocalizedText,
)

data class SagaFilmFormatChoice(
    val id: SagaFilmFormat,
    val title: LocalizedText,
    @DrawableRes val icon: Int,
)

data class SagaFilmMusicChoice(
    val id: String,
    val title: LocalizedText,
    /** How it sounds, under its title. */
    val mood: LocalizedText,
)

data class SagaFilmMusicSetup(
    /** "Music". */
    val label: LocalizedText,
    /** Every track, in order. */
    val choices: List<SagaFilmMusicChoice>,
    val selectedID: String,
    /** Whether the chosen track is playing now: the button shows stop. */
    val isPlaying: Boolean,
    /** "Listen to the music" or "Stop the music": the button's label for TalkBack. */
    val actionTitle: LocalizedText,
)

data class SagaFilmSetup(
    val childLabel: LocalizedText,
    val periodLabel: LocalizedText,
    val formatLabel: LocalizedText,
    /** Where the film is made and that it isn't kept. */
    val note: LocalizedText,
    /** One per child, when there are several. Empty for one child. */
    val children: List<SagaFilmChildChoice>,
    val selectedChildID: UUID,
    val periods: List<SagaFilmPeriodChoice>,
    val selectedPeriodID: String,
    val formats: List<SagaFilmFormatChoice>,
    val selectedFormat: SagaFilmFormat,
    /** The film's music and the button that plays it first (ADR-0046 §2, §3). */
    val music: SagaFilmMusicSetup,
    /** The "Dates in the film" switch and what dates give away (ADR-0041 §5). */
    val datesLabel: LocalizedText,
    val datesNote: LocalizedText,
    val showsDates: Boolean,
    /** Why the last film wasn't finished: the dad left the app, or it failed. `null` after a cancel. */
    val notice: LocalizedText?,
    /** "Make the film", or "Make it again" under a notice. `null` when the period has nothing in it. */
    val makeTitle: LocalizedText?,
    /** Shown instead of the make button. Never says what the dad didn't do (ADR-0006). */
    val emptyMessage: LocalizedText?,
)

data class SagaFilmMaking(
    val title: LocalizedText,
    /** From 0 to 1; it never goes back. The view writes it as a percentage in the app's language. */
    val progress: Double,
    val note: LocalizedText,
    val cancelTitle: LocalizedText,
)

data class SagaFilmMade(
    /** The film's file in the cache, to play, share and save. */
    val file: File,
    /** The film's name as the share sheet and the gallery show it, e.g. "Άννα – DadSaga". */
    val title: String,
    val format: SagaFilmFormat,
    val shareTitle: LocalizedText,
    val saveTitle: LocalizedText,
    val note: LocalizedText,
    val anotherTitle: LocalizedText,
    /** Where saving to the gallery is (ADR-0123 §6): Android's own, iOS's share sheet saves it. */
    val save: SagaFilmSave,
)

/** Saving the made film to the gallery. */
sealed interface SagaFilmSave {
    data object Idle : SagaFilmSave

    data object Saving : SagaFilmSave

    data class Saved(
        val message: LocalizedText,
    ) : SagaFilmSave

    data class Failed(
        val message: LocalizedText,
    ) : SagaFilmSave
}
