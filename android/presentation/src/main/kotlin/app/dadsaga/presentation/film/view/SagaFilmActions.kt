package app.dadsaga.presentation.film.view

import app.dadsaga.presentation.film.SagaFilmFormat
import app.dadsaga.presentation.film.SagaFilmMade
import java.util.UUID

/** What the dad does on the film sheet, as iOS's sheet calls its view model; the tests pass a recorder. */
@Suppress("TooManyFunctions") // One per thing the dad does on the sheet.
interface SagaFilmActions {
    fun close()

    fun reload()

    fun selectChild(id: UUID)

    fun selectPeriod(id: String)

    fun selectFormat(format: SagaFilmFormat)

    fun selectMusic(id: String)

    fun listenToMusic()

    fun stopMusic()

    fun setShowsDates(showsDates: Boolean)

    /** [reduceMotion]: animations off as they are at the tap (ADR-0095). */
    fun makeFilm(reduceMotion: Boolean)

    fun cancel()

    fun makeAnother()

    fun saveToGallery()

    /** Opens the system's share sheet on the made film (ADR-0123 §5). */
    fun share(made: SagaFilmMade)
}
