package app.dadsaga.presentation.onboarding

import app.dadsaga.application.LoadContentCatalogUseCase
import app.dadsaga.application.SaveProfileUseCase
import app.dadsaga.application.StubError
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.HeroClass
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.PlayerProfile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** iOS's `HeroStub`: two heroes, listed out of their order, and the moment the tests start at. */
object OnboardingStub {
    val today: Instant = Instant.ofEpochSecond(1_000_000)

    val catalog =
        ContentCatalog(
            worlds = emptyList(),
            quests = emptyList(),
            bosses = emptyList(),
            firsts = emptyList(),
            heroClasses =
                listOf(
                    HeroClass(
                        "h-cool",
                        2,
                        LocalizedText(el = "Cool Μπαμπάς", en = "Cool Dad"),
                        LocalizedText(el = "Πάντα ψύχραιμος.", en = "Always calm."),
                        look = "cool",
                    ),
                    HeroClass(
                        "h-super",
                        1,
                        LocalizedText(el = "Σούπερ Μπαμπάς", en = "Super Dad"),
                        LocalizedText(el = "Τα προλαβαίνει όλα.", en = "Gets it all done."),
                        look = "hero",
                    ),
                ),
        )
}

/** The catalog as given, or a throw. */
class StubLoadCatalog(
    private val answer: suspend () -> ContentCatalog = { OnboardingStub.catalog },
) : LoadContentCatalogUseCase {
    override suspend fun execute(): ContentCatalog = answer()
}

/** Fails the first read, then gives the catalog: iOS's `FlakyLoadCatalog`. */
class FlakyLoadCatalog : LoadContentCatalogUseCase {
    private var reads = 0

    override suspend fun execute(): ContentCatalog {
        reads += 1
        if (reads == 1) throw StubError()
        return OnboardingStub.catalog
    }
}

/** Records each save; fails the next one when told, and waits on [gate] when given one. */
class SpySaveProfile : SaveProfileUseCase {
    val saved = mutableListOf<PlayerProfile>()
    var savedOn: Instant? = null
    var failNext = false
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun execute(
        profile: PlayerProfile,
        date: Instant,
    ) {
        gate?.await()
        if (failNext) {
            failNext = false
            throw StubError()
        }
        saved += profile
        savedOn = date
    }
}

/** A clock the test moves. */
class TestClock(
    var now: Instant = OnboardingStub.today,
)

/**
 * A scope of its own inside the test's background scope, never on Main: a view model cancels the scope it is given
 * when cleared, and must not cancel the test's other coroutines with it.
 */
fun TestScope.childScope(): CoroutineScope =
    CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext.job))

/** Onboarding in a [childScope], its first read done. */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.onboarding(
    save: SaveProfileUseCase = SpySaveProfile(),
    load: LoadContentCatalogUseCase = StubLoadCatalog(),
    clock: TestClock = TestClock(),
    zone: ZoneId = ZoneOffset.UTC,
    scope: CoroutineScope = childScope(),
    onFinished: () -> Unit = {},
): OnboardingViewModel =
    OnboardingViewModel(
        loadCatalog = load,
        saveProfile = save,
        onFinished = onFinished,
        now = { clock.now },
        zone = { zone },
        scope = scope,
    ).also { runCurrent() }

/** The form; fails the test elsewhere. */
val OnboardingViewModel.loaded: OnboardingViewState.Loaded
    get() = state.value as? OnboardingViewState.Loaded ?: error("Expected the form, got ${state.value}")

/** Names the first child [name], continues and chooses [hero]. */
fun OnboardingViewModel.readyToFinish(
    name: String = "Νίκος",
    hero: String = "h-cool",
) {
    setName(loaded.children[0].id, name)
    continueToHero()
    selectHero(hero)
}
