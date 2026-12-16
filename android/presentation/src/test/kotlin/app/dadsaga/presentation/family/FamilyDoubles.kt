package app.dadsaga.presentation.family

import app.dadsaga.application.BringBackChildUseCase
import app.dadsaga.application.DeleteChildForGoodUseCase
import app.dadsaga.application.FamilyOverview
import app.dadsaga.application.GetFamilyUseCase
import app.dadsaga.application.ProfileEditError
import app.dadsaga.application.ProfileEditException
import app.dadsaga.application.StubError
import app.dadsaga.application.UpdateFamilyUseCase
import app.dadsaga.application.testDad
import app.dadsaga.domain.Child
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.LookOption
import app.dadsaga.domain.LookPart
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.presentation.hero.HeroSettingsViewModelTests
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.onboarding.TestClock
import app.dadsaga.presentation.onboarding.childScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

/** My family in a [childScope], its first read done; the zone is read on every use, so a test can move the phone. */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.myFamily(
    getFamily: GetFamilyUseCase = StubGetFamily(),
    update: UpdateFamilyUseCase = SpyUpdateFamily(),
    bringBack: BringBackChildUseCase = BringBackChildUseCase { error("This test brings no one back.") },
    deleteForGood: DeleteChildForGoodUseCase = DeleteChildForGoodUseCase { _, _ -> error("This test deletes no one.") },
    clock: TestClock = TestClock(HomeStub.today),
    zone: () -> ZoneId = { ZoneOffset.UTC },
    onClose: () -> Unit = {},
): FamilyViewModel =
    FamilyViewModel(
        getFamily = getFamily,
        updateFamily = update,
        bringBack = bringBack,
        deleteForGood = deleteForGood,
        onClose = onClose,
        now = { clock.now },
        zone = zone,
        scope = childScope(),
    ).also { runCurrent() }

/** The form; fails the test elsewhere. */
val FamilyViewModel.form: FamilyForm
    get() = (state.value as? FamilyViewState.Loaded)?.form ?: error("Expected the family, got ${state.value}")

/** The children's names on screen. */
val FamilyViewModel.names: List<String> get() = form.children.map { it.name }

/** iOS's `StubGetFamily`: [profile] with every option of a child's look, named after its part and id. */
class StubGetFamily(
    private val profile: PlayerProfile? = HomeStub.profile,
) : GetFamilyUseCase {
    override suspend fun execute(): FamilyOverview? = profile?.let { FamilyOverview(it, lookOptions) }

    companion object {
        val lookOptions: List<LookOption> = HeroSettingsViewModelTests.options.filter { it.part is LookPart.Child }
    }
}

/** iOS's `SpyUpdateFamily`: the last edit and its date; fails the next save when told, holds it when asked. */
class SpyUpdateFamily : UpdateFamilyUseCase {
    var saved: FamilyEdit? = null
        private set
    var savedOn: Instant? = null
        private set
    var failNext = false
    private var gate: CompletableDeferred<Unit>? = null

    /** The next save waits until the gate opens. */
    fun holdNext(): CompletableDeferred<Unit> = CompletableDeferred<Unit>().also { gate = it }

    override suspend fun execute(
        edit: FamilyEdit,
        date: Instant,
    ) {
        gate?.let {
            gate = null
            it.await()
        }
        if (failNext) {
            failNext = false
            throw StubError()
        }
        saved = edit
        savedOn = date
    }
}

/**
 * iOS's `FakeFamily`: one family, read and changed as the store would; removed children keep their place in the order.
 * A save keeps only removals, which is what these tests need of it. [holdNext] holds the next write.
 */
class FakeFamily(
    children: List<Pair<Child, Boolean>>,
) : GetFamilyUseCase,
    UpdateFamilyUseCase {
    private var children = children.toMutableList()
    var fails = false
    var failsReading = false
    val deletedForGood = mutableListOf<UUID>()
    private var gate: CompletableDeferred<Unit>? = null

    val bringBack = BringBackChildUseCase { id -> bringBack(id) }
    val deleteForGood = DeleteChildForGoodUseCase { id, _ -> deleteForGood(id) }

    fun holdNext(): CompletableDeferred<Unit> = CompletableDeferred<Unit>().also { gate = it }

    override suspend fun execute(): FamilyOverview {
        if (failsReading) throw StubError()
        val profile =
            PlayerProfile(
                id = testDad,
                children = children.filter { !it.second }.map { it.first },
                heroClassID = "h-cool",
                removedChildren = children.filter { it.second }.map { it.first },
            )
        return FamilyOverview(profile, StubGetFamily.lookOptions)
    }

    override suspend fun execute(
        edit: FamilyEdit,
        date: Instant,
    ) {
        waitIfHeld()
        children =
            children.map { (child, removed) -> child to (removed || child.id in edit.removedIDs) }.toMutableList()
    }

    private suspend fun bringBack(id: UUID) {
        waitIfHeld()
        if (fails) throw StubError()
        val index = children.indexOfFirst { it.first.id == id && it.second }
        if (index < 0) throw ProfileEditException(ProfileEditError.NotRemoved)
        children[index] = children[index].first to false
    }

    private fun deleteForGood(id: UUID) {
        if (fails) throw StubError()
        if (children.none { it.first.id == id && it.second }) throw ProfileEditException(ProfileEditError.NotRemoved)
        children.removeAll { it.first.id == id }
        deletedForGood += id
    }

    private suspend fun waitIfHeld() {
        gate?.let {
            gate = null
            it.await()
        }
    }
}
