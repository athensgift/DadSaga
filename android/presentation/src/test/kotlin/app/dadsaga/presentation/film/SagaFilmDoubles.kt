package app.dadsaga.presentation.film

import app.dadsaga.application.ChooseSagaFilmPhotosUseCase
import app.dadsaga.application.GetSagaFilmUseCase
import app.dadsaga.application.SagaFilmFixture
import app.dadsaga.application.Soundtrack
import app.dadsaga.domain.SagaPeriod
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

// The Swift core's `SagaFilmFakes`, and Android's saving.

/**
 * A renderer whose films end when the test says: [finish] with a file, [fail] with an error, or the caller cancels.
 * It records the scripts asked for and the discards.
 */
class FakeSagaFilmRendering : SagaFilmRendering {
    val scripts = mutableListOf<SagaFilmScript>()

    /** The films on the phone: made, and not discarded since. */
    val films = mutableListOf<File>()
    var cancels = 0
        private set

    /** A cancel comes too late to stop the film: it is made all the same. */
    var finishesDespiteCancel = false
    private var progress: ((Double) -> Unit)? = null
    private var result: CompletableDeferred<File>? = null

    override suspend fun render(
        script: SagaFilmScript,
        progress: (Double) -> Unit,
    ): File {
        scripts += script
        this.progress = progress
        val result = CompletableDeferred<File>().also { this.result = it }
        if (finishesDespiteCancel) return withContext(NonCancellable) { result.await() }.also { films += it }
        try {
            return result.await().also { films += it }
        } catch (cancelled: CancellationException) {
            cancels += 1
            throw cancelled
        } finally {
            this.progress = null
        }
    }

    /** Set by a test to hold a deletion under way until it is completed. */
    var deleting: CompletableDeferred<Unit>? = null

    override suspend fun discard(film: File) {
        deleting?.await()
        films -= film
    }

    fun report(value: Double) = checkNotNull(progress) { "No film is being made." }(value)

    fun finish(file: File = File("DadSaga-Anna.mp4")) = checkNotNull(result).complete(file)

    fun fail(error: Throwable) = checkNotNull(result).completeExceptionally(error)
}

/** Previews that play until the test ends them ([end]) or the caller cancels; it records the tracks played. */
class FakeMusicPreviewing : SagaMusicPreviewing {
    val played = mutableListOf<String>()
    var stopped = 0
        private set

    /** The port's contract: a cancelled preview may return rather than throw, and so end after a newer one began. */
    var returnsOnCancel = false
    private var playing: CompletableDeferred<Unit>? = null

    override suspend fun play(
        track: Soundtrack,
        seconds: Double,
    ) {
        played += track.id
        val playing = CompletableDeferred<Unit>().also { this.playing = it }
        try {
            playing.await()
        } catch (cancelled: CancellationException) {
            stopped += 1
            if (!returnsOnCancel) throw cancelled
        }
    }

    /** The preview played to its end. */
    fun end() = checkNotNull(playing).complete(Unit)
}

/** Saves that end when the test says, or hang until cancelled; it records what was saved. */
class FakeFilmSaving : SagaFilmSaving {
    val saved = mutableListOf<Pair<File, String>>()
    var cancels = 0
        private set
    private var result: CompletableDeferred<SagaFilmSaveResult>? = null

    override suspend fun save(
        film: File,
        displayName: String,
    ): SagaFilmSaveResult {
        saved += film to displayName
        val result = CompletableDeferred<SagaFilmSaveResult>().also { this.result = it }
        try {
            return result.await()
        } catch (cancelled: CancellationException) {
            cancels += 1
            throw cancelled
        }
    }

    fun end(result: SagaFilmSaveResult) = checkNotNull(this.result).complete(result)
}

/** The film's reads, held until the test lets the one it names through: for answers that come out of order. */
class GatedGetSagaFilm(
    private val base: GetSagaFilmUseCase,
) : GetSagaFilmUseCase {
    private val gates = mutableListOf<CompletableDeferred<Unit>>()
    var holds = false

    override suspend fun execute(
        childID: UUID?,
        period: SagaPeriod?,
        date: Instant,
    ) = run {
        if (holds) CompletableDeferred<Unit>().also { gates += it }.await()
        base.execute(childID, period, date)
    }

    fun release(index: Int) = gates[index].complete(Unit)
}

/**
 * The sheet over [fixture]'s family, in a supervised scope of its own inside the test's background scope (a failed
 * film must not end the test), on the day [fixture]'s Άννα turns one, its first read done.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.filmSheet(
    fixture: SagaFilmFixture,
    renderer: FakeSagaFilmRendering = FakeSagaFilmRendering(),
    previewer: FakeMusicPreviewing = FakeMusicPreviewing(),
    saver: FakeFilmSaving = FakeFilmSaving(),
    getFilm: GetSagaFilmUseCase = fixture.sut(),
    choosePhotos: ChooseSagaFilmPhotosUseCase = ChooseSagaFilmPhotosUseCase { it },
    request: SagaFilmRequest = SagaFilmRequest(),
    clock: FilmClock = FilmClock(fixture.date(months = 12)),
): SagaFilmViewModel =
    SagaFilmViewModel(
        request = request,
        useCases =
            SagaFilmUseCases(
                getFilm = getFilm,
                setDates = { fixture.choices.setShowsDates(it) },
                setMusic = { fixture.choices.setSoundtrackID(it) },
                choosePhotos = choosePhotos,
            ),
        renderer = renderer,
        previewer = previewer,
        saver = saver,
        zone = { ZoneOffset.UTC },
        now = { clock.now },
        scope = CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext.job)),
    ).also {
        it.onAppear()
        runCurrent()
    }

/** The sheet's clock, moved by the test. */
class FilmClock(
    var now: Instant,
)

val SagaFilmViewModel.ready: SagaFilmSetup
    get() = (state.value as? SagaFilmViewState.Ready)?.setup ?: error("Expected the choices, got ${state.value}")

val SagaFilmViewModel.made: SagaFilmMade
    get() = (state.value as? SagaFilmViewState.Made)?.made ?: error("Expected the film, got ${state.value}")

val SagaFilmViewModel.making: SagaFilmMaking
    get() =
        (state.value as? SagaFilmViewState.Making)?.making
            ?: error("Expected a film being made, got ${state.value}")
