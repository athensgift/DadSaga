package app.dadsaga.presentation.film

import androidx.lifecycle.ViewModel
import app.dadsaga.application.SagaFilm
import app.dadsaga.application.Soundtrack
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * Presenter for the film sheet (ADR-0036, ADR-0037 §4, ADR-0123 §2), iOS's `SagaFilmViewModel`: the dad chooses a
 * child, a period, a format and the music (ADR-0046), the film is made, and he watches, shares and saves it. It builds
 * the film's script and hands it to a [SagaFilmRendering], plays music through a [SagaMusicPreviewing] and saves
 * through a [SagaFilmSaving], so it knows nothing of how a film is drawn, a sound played or a file stored.
 *
 * Its actions run on the main thread, as the sheet calls them. Those that start work return its [Job], which the
 * tests join; the sheet ignores it.
 */
@Suppress("TooManyFunctions", "LongParameterList") // iOS's actions, one function each, and its initializer.
class SagaFilmViewModel(
    private var request: SagaFilmRequest,
    private val useCases: SagaFilmUseCases,
    private val renderer: SagaFilmRendering,
    private val previewer: SagaMusicPreviewing,
    private val saver: SagaFilmSaving,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val now: () -> Instant = Instant::now,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow<SagaFilmViewState>(SagaFilmViewState.Loading)
    val state: StateFlow<SagaFilmViewState> = mutableState.asStateFlow()

    /** The sheet's title, whatever it shows. */
    val title: LocalizedText = Strings.sagaFilm

    /** What the choices are about; `null` until it has loaded. */
    private var film: SagaFilm? = null
    private var format = SagaFilmFormat.VERTICAL

    /**
     * The dates switch: taken from the first film loaded, then the sheet's own, so another child or period doesn't
     * reset it (ADR-0041 §5). `null` until a film has loaded.
     */
    private var showsDates: Boolean? = null

    /** The chosen track: taken from the first film loaded, then the sheet's own, like [showsDates] (ADR-0046 §4). */
    private var soundtrackID: String? = null

    /** The last save of a choice, so dates and music are saved one after another and the newest wins. */
    private var saving: Job? = null

    /** The track playing for the dad to hear, if any (ADR-0046 §3). */
    private var listening: Job? = null

    /** Counts the previews started, so one ending late never clears a newer one. */
    private var listens = 0

    /** Why the last film wasn't finished, shown over the choices until the dad changes one or makes it again. */
    private var notice: LocalizedText? = null
    private var filmJob: Deferred<Pair<File, SagaFilmScript>>? = null

    /** This sheet's film on the phone, from the moment the renderer returns it until it is discarded (ADR-0135). */
    private var ownFilm: File? = null

    /** Saving the made film to the gallery, if under way. */
    private var saveJob: Job? = null
    private var leaving: Job? = null

    /** Counts the films started, so progress and results of an earlier one are never shown for a later one. */
    private var generation = 0

    /** Counts the films asked for, so only the newest answer is shown, and none once a film is being made. */
    private var loads = 0
    private var leftTheApp = false

    /** When the last film failed for a reason the sheet didn't know, while the choices still say so. */
    private var failedAt: Instant? = null

    /** Loads the film the sheet was opened for. Appearing again, from under the share sheet say, changes nothing. */
    fun onAppear(): Job? {
        if (state.value !is SagaFilmViewState.Loading) return null
        return scope.launch { load(request) }
    }

    /** Tries again after the film couldn't be read. */
    fun reload(): Job? {
        if (state.value !is SagaFilmViewState.Unavailable) return null
        return scope.launch { load(request) }
    }

    /** Another child's film, for the period the day suggests for them. */
    fun selectChild(id: UUID): Job? {
        if (state.value !is SagaFilmViewState.Ready || id == film?.child?.id) return null
        return scope.launch { load(SagaFilmRequest(childID = id)) }
    }

    fun selectPeriod(id: String): Job? {
        val film = film?.takeIf { state.value is SagaFilmViewState.Ready && id != it.period.choiceID }
        val period = film?.choosablePeriods?.firstOrNull { it.choiceID == id } ?: return null
        return scope.launch { load(SagaFilmRequest(childID = film.child.id, period = period)) }
    }

    fun selectFormat(format: SagaFilmFormat) {
        if (state.value !is SagaFilmViewState.Ready || format == this.format) return
        this.format = format
        showChoices(notice = null)
    }

    /**
     * Turns the film's dates on or off at once, and remembers it for the next films. Saves run one after another, so
     * the newest choice is the one kept; the returned job ends once this one is saved.
     */
    fun setShowsDates(showsDates: Boolean): Job? {
        if (state.value !is SagaFilmViewState.Ready || showsDates == this.showsDates) return null
        this.showsDates = showsDates
        showChoices(notice = null)
        return save { useCases.setDates.execute(showsDates) }
    }

    /**
     * Chooses the film's music and remembers it for the next films. A track playing switches to the new one, from its
     * start; nothing starts playing otherwise. The returned job ends once this choice is saved.
     */
    fun selectMusic(id: String): Job? {
        val film = film?.takeIf { state.value is SagaFilmViewState.Ready && id != music?.id }
        val track = film?.soundtracks?.firstOrNull { it.id == id } ?: return null
        soundtrackID = id
        if (listening != null) {
            stopListening()
            startListening(track)
        }
        showChoices(notice = null)
        return save { useCases.setMusic.execute(id) }
    }

    /** Plays the chosen track's start, as the film will open (ADR-0046 §3). Nothing plays until the dad asks. */
    fun listenToMusic() {
        val music = music
        if (state.value !is SagaFilmViewState.Ready || listening != null || music == null) return
        startListening(music)
        refreshChoices()
    }

    fun stopMusic() {
        if (listening == null) return
        stopListening()
        refreshChoices()
    }

    /**
     * Makes the film of the choices on screen and shows it. The job ends once it is made, cancelled or has failed.
     *
     * @param reduceMotion animations off as they are now; the film keeps its photos still (ADR-0036 §9, ADR-0095).
     */
    fun makeFilm(reduceMotion: Boolean): Job? {
        val setup = (state.value as? SagaFilmViewState.Ready)?.setup
        val film = film
        val music = music
        if (setup?.makeTitle == null || film == null || music == null) return null
        generation += 1
        val current = generation
        // A choice still loading no longer counts: the film is of the choices on screen.
        loads += 1
        leftTheApp = false
        stopListening()
        val builder = SagaFilmScriptBuilder(zone())
        val format = format
        val showsDates = showsDates ?: film.showsDates
        mutableState.value = SagaFilmViewState.Making(making(0.0))
        // The photos that can't be read are left out first, only as the film is made (ADR-0047 §4); the sheet showed
        // the same scenes, so nothing on it changes.
        val task =
            scope.async(start = CoroutineStart.LAZY) {
                val chosen = useCases.choosePhotos.execute(film)
                // A cancel while choosing returns the film unchanged: stop here, before the renderer starts.
                ensureActive()
                if (!chosen.hasSomethingToShow) throw NothingToShow()
                val script = builder.script(chosen, format, reduceMotion, showsDates, music)
                // One finished too late for its cancel was never shown, and is still here.
                discardOwnFilm()
                val file = renderer.render(script) { show(it, current) }
                ownFilm = file
                file to script
            }
        filmJob = task
        return scope.launch {
            val result = runCatching { task.await() }
            // Closing the sheet meanwhile has already put the choices back and thrown the film away.
            if (generation != current) return@launch
            filmJob = null
            result.fold(onSuccess = { (file, script) -> showMade(file, script) }, onFailure = ::showFailure)
        }
    }

    /** Stops the film being made and goes back to the choices, without a word. */
    fun cancel() {
        filmJob?.cancel()
    }

    /**
     * The app left the screen: the film stops, as iOS's does, and the choices then say why (ADR-0036 §10, ADR-0084
     * §7, ADR-0123 §8). The music stops too.
     */
    fun appWentToBackground() {
        stopListening()
        when (state.value) {
            is SagaFilmViewState.Making -> {
                leftTheApp = true
                filmJob?.cancel()
            }

            is SagaFilmViewState.Ready -> {
                val failedAt = failedAt
                if (failedAt != null && Duration.between(failedAt, now()) <= LEAVING_GRACE) {
                    showChoices(notice = Strings.filmInterrupted)
                } else {
                    refreshChoices()
                }
            }

            SagaFilmViewState.Loading, is SagaFilmViewState.Unavailable, is SagaFilmViewState.Made -> {
                Unit
            }
        }
    }

    /** Saves the made film to the gallery (ADR-0123 §6). A second tap while it saves, or once saved, does nothing. */
    fun saveToGallery(): Job? {
        val made =
            (state.value as? SagaFilmViewState.Made)?.made?.takeIf {
                it.save == SagaFilmSave.Idle || it.save is SagaFilmSave.Failed
            } ?: return null
        mutableState.value = SagaFilmViewState.Made(made.copy(save = SagaFilmSave.Saving))
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                val save =
                    when (saver.save(made.file, made.title)) {
                        SagaFilmSaveResult.SAVED -> SagaFilmSave.Saved(Strings.filmSaved)
                        SagaFilmSaveResult.NOT_ENOUGH_SPACE -> SagaFilmSave.Failed(Strings.notEnoughSpace)
                        SagaFilmSaveResult.FAILED -> SagaFilmSave.Failed(Strings.filmSaveFailed)
                    }
                val shown = (state.value as? SagaFilmViewState.Made)?.made
                if (shown?.file == made.file) mutableState.value = SagaFilmViewState.Made(shown.copy(save = save))
            }
        saveJob = job
        job.start()
        return job
    }

    /**
     * From the finished film back to the choices. The film isn't kept; a save to the gallery under way ends first, so
     * the dad's tap on "Save to gallery" is never lost.
     */
    fun makeAnother(): Job? {
        if (state.value !is SagaFilmViewState.Made) return null
        // A second tap while a save ends waits with the first.
        return leaving?.takeIf { it.isActive } ?: scope
            .launch(start = CoroutineStart.LAZY) {
                finishSaving()
                // The choices come first, so nothing on screen shares or plays a film being deleted.
                if (state.value is SagaFilmViewState.Made) showChoices(notice = null)
                discardOwnFilm()
            }.also {
                leaving = it
                it.start()
            }
    }

    /**
     * The sheet was dismissed: stops a film being made, waits until it has stopped and a save to the gallery has
     * ended, and deletes this sheet's film, never another's (ADR-0135). Safe to call more than once. The caller runs
     * it so that it isn't cancelled halfway (ADR-0123 §1).
     */
    suspend fun close() {
        generation += 1
        loads += 1
        val preview = listening
        stopListening()
        preview?.join()
        finishSaving()
        val task = filmJob
        filmJob = null
        task?.cancel()
        task?.join()
        when (state.value) {
            is SagaFilmViewState.Making, is SagaFilmViewState.Made -> showChoices(notice = null)
            is SagaFilmViewState.Ready -> refreshChoices()
            SagaFilmViewState.Loading, is SagaFilmViewState.Unavailable -> Unit
        }
        // A choice the dad made is still remembered for the next sheet.
        saving?.join()
        // "Make another" may be deleting the film: gone by the time this returns.
        leaving?.join()
        discardOwnFilm()
    }

    private suspend fun discardOwnFilm() {
        val film = ownFilm ?: return
        ownFilm = null
        renderer.discard(film)
    }

    // Building

    /** The chosen track, or the film's own until one is chosen; `null` until a film has loaded. */
    private val music: Soundtrack?
        get() {
            val film = film ?: return null
            return film.soundtracks.firstOrNull { it.id == soundtrackID } ?: film.soundtrack
        }

    private suspend fun load(request: SagaFilmRequest) {
        loads += 1
        val current = loads
        this.request = request
        val film =
            try {
                useCases.getFilm.execute(request.childID, request.period, now())
            } catch (error: CancellationException) {
                throw error
            } catch (
                @Suppress("TooGenericExceptionCaught", "SwallowedException") error: Exception,
            ) {
                // iOS's `try?`: a store that can't be read and no bundled music both say "Try again".
                null
            }
        if (current != loads) return
        if (film == null) return showUnavailable()
        this.film = film
        if (showsDates == null) showsDates = film.showsDates
        if (soundtrackID == null) soundtrackID = film.soundtrack.id
        showChoices(notice = null)
    }

    private fun showUnavailable() {
        stopListening()
        mutableState.value = SagaFilmViewState.Unavailable(SagaFilmNotice(Strings.theFilmCantBeMade, Strings.tryAgain))
    }

    private fun showChoices(notice: LocalizedText?) {
        this.notice = notice
        failedAt = null
        val film = film ?: return
        val music = music ?: return
        mutableState.value = SagaFilmViewState.Ready(SagaFilmSetupBuilder(zone()).setup(film, choices(music, film)))
    }

    /** Shows the choices as they are now, keeping the notice and when the last film failed. */
    private fun refreshChoices() {
        val film = film?.takeIf { state.value is SagaFilmViewState.Ready } ?: return
        val music = music ?: return
        mutableState.value = SagaFilmViewState.Ready(SagaFilmSetupBuilder(zone()).setup(film, choices(music, film)))
    }

    private fun choices(
        music: Soundtrack,
        film: SagaFilm,
    ) = SagaFilmChoices(
        format = format,
        showsDates = showsDates ?: film.showsDates,
        music = music,
        isListening = listening != null,
        notice = notice,
    )

    private fun showMade(
        file: File,
        script: SagaFilmScript,
    ) {
        mutableState.value =
            SagaFilmViewState.Made(
                SagaFilmMade(
                    file = file,
                    title = script.title,
                    format = script.format,
                    shareTitle = Strings.shareTheFilm,
                    saveTitle = Strings.saveToGallery,
                    note = SagaFilmSetupBuilder.KEEPING_NOTE,
                    anotherTitle = Strings.makeAnother,
                    save = SagaFilmSave.Idle,
                ),
            )
    }

    private fun showFailure(error: Throwable) {
        when {
            leftTheApp -> {
                showChoices(notice = Strings.filmInterrupted)
            }

            error is CancellationException -> {
                showChoices(notice = null)
            }

            else -> {
                showChoices(notice = failedFilmNotice(error))
                // A full disk isn't the dad leaving the app, however soon he leaves after it.
                if (!error.isLasting) failedAt = now()
            }
        }
    }

    /** Saves after the save before, so the newest choice is the one kept. */
    private fun save(operation: suspend () -> Unit): Job {
        val previous = saving
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                previous?.join()
                operation()
            }
        saving = job
        job.start()
        return job
    }

    /** Waits for a save to the gallery under way: a second or two for a film, and the dad asked for it. */
    private suspend fun finishSaving() {
        // Not cleared before the wait: every caller waits for the same save.
        saveJob?.join()
    }

    /** Progress only rises, and only for the film being made now. */
    private fun show(
        value: Double,
        generation: Int,
    ) {
        val shown = (state.value as? SagaFilmViewState.Making)?.making ?: return
        if (generation != this.generation || value <= shown.progress) return
        mutableState.value = SagaFilmViewState.Making(making(minOf(1.0, value)))
    }

    private fun making(progress: Double) =
        SagaFilmMaking(
            title = Strings.makingYourFilm,
            progress = progress,
            note = Strings.keepOpenWhileFilmMade,
            cancelTitle = Strings.cancel,
        )

    // Music

    private fun startListening(track: Soundtrack) {
        listens += 1
        val current = listens
        // Started after it is kept, so a track that can't be played and returns at once is cleared, not left playing.
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                previewer.play(track, PREVIEW_SECONDS)
                endListening(current)
            }
        listening = job
        job.start()
    }

    /** A preview that played to its end offers listening again, unless a newer one started meanwhile. */
    private fun endListening(current: Int) {
        if (current != listens) return
        listening = null
        refreshChoices()
    }

    private fun stopListening() {
        listens += 1
        listening?.cancel()
        listening = null
    }

    /** The film had nothing left to show once its photos were chosen (iOS's `SagaFilmRenderError.nothingToShow`). */
    internal class NothingToShow : Exception("nothing to show")

    private companion object {
        /**
         * A film can fail a moment before the sheet hears that the app left. For this long after a failure, the app
         * going to the background still explains it.
         */
        val LEAVING_GRACE: Duration = Duration.ofSeconds(3)

        /** How long the button plays a track's start. */
        const val PREVIEW_SECONDS = 20.0

        /** Trying again at once wouldn't help, and the dad leaving the app didn't cause it. */
        val Throwable.isLasting: Boolean
            get() = this is SagaFilmRenderException.NotEnoughSpace || this is NothingToShow

        fun failedFilmNotice(error: Throwable): LocalizedText =
            when (error) {
                is SagaFilmRenderException.NotEnoughSpace -> Strings.notEnoughSpace
                is NothingToShow -> Strings.theFilmCantBeMade
                else -> Strings.filmFailed
            }
    }
}
