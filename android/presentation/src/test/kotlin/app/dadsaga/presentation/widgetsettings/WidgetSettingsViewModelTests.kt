package app.dadsaga.presentation.widgetsettings

import app.dadsaga.application.GetProfileUseCase
import app.dadsaga.application.profile
import app.dadsaga.domain.Child
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.onboarding.childScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException
import java.util.UUID

/** The widget's page (ADR-0114 §6). */
@OptIn(ExperimentalCoroutinesApi::class)
class WidgetSettingsViewModelTests {
    private val nikos = Child(name = "Νίκος", birthDay = null)
    private val lena = Child(name = "Λένα", birthDay = null)
    private val family = GetProfileUseCase { profile(listOf(nikos, lena)) }
    private val saved = mutableListOf<Pair<UUID?, Boolean>>()

    private fun TestScope.page(
        getProfile: GetProfileUseCase = family,
        childID: UUID? = null,
        showsPhoto: Boolean = true,
        scope: CoroutineScope = childScope(),
        store: suspend (UUID?, Boolean) -> Unit = { child, photo -> saved += child to photo },
    ) = WidgetSettingsViewModel(getProfile, childID, showsPhoto, store, scope).also { runCurrent() }

    private val WidgetSettingsViewModel.loaded get() = state.value as WidgetSettingsViewState.Loaded

    @Test
    fun `given a widget never configured, when the page opens, then the first child and the photo are chosen`() =
        runTest {
            val sut = page()

            assertEquals(listOf("Νίκος", "Λένα"), sut.loaded.children.map { it.name })
            assertEquals(nikos.id, sut.loaded.selectedID)
            assertTrue(sut.loaded.showsPhoto)
        }

    @Test
    fun `given a stored choice, when the page opens, then it shows it`() =
        runTest {
            val sut = page(childID = lena.id, showsPhoto = false)

            assertEquals(lena.id, sut.loaded.selectedID)
            assertFalse(sut.loaded.showsPhoto)
        }

    @Test
    fun `given changes, when saving, then they are stored once and the page is done`() =
        runTest {
            val sut = page()
            sut.selectChild(lena.id)
            sut.setShowsPhoto(false)
            runCurrent()
            assertTrue(saved.isEmpty())

            sut.save()
            sut.save()
            runCurrent()

            assertEquals(listOf<Pair<UUID?, Boolean>>(lena.id to false), saved)
            assertTrue(sut.loaded.isSaved)
        }

    @Test
    fun `given the stored child left the family, when only the photo changes, then the stored child is kept`() =
        runTest {
            val removed = UUID.randomUUID()
            val sut = page(childID = removed)
            assertEquals(nikos.id, sut.loaded.selectedID)

            sut.setShowsPhoto(false)
            sut.save()
            runCurrent()

            assertEquals(listOf<Pair<UUID?, Boolean>>(removed to false), saved)
        }

    @Test
    fun `given the stored child left the family, when the dad taps the first, then that one is stored`() =
        runTest {
            val sut = page(childID = UUID.randomUUID())

            sut.selectChild(nikos.id)
            sut.save()
            runCurrent()

            assertEquals(listOf<Pair<UUID?, Boolean>>(nikos.id to true), saved)
        }

    @Test
    fun `given no family or a store that can't be read, when the page opens, then it says so and saves nothing`() =
        runTest {
            for (getProfile in listOf(GetProfileUseCase { null }, GetProfileUseCase { throw IOException() })) {
                val sut = page(getProfile)
                sut.save()
                runCurrent()

                assertEquals(WidgetSettingsViewState.Unavailable(Strings.openDadsagaToStartThe), sut.state.value)
            }
            assertTrue(saved.isEmpty())
        }

    @Test
    fun `given a save that fails, when saving, then the page stays with the choice and can save again`() =
        runTest {
            var fails = true
            val sut =
                page { child, photo ->
                    if (fails) throw IOException()
                    saved += child to photo
                }
            sut.selectChild(lena.id)
            sut.save()
            runCurrent()
            assertEquals(Strings.saveFailed, sut.loaded.error)
            assertEquals(lena.id, sut.loaded.selectedID)
            assertFalse(sut.loaded.isSaved)

            fails = false
            sut.save()
            runCurrent()

            assertNull(sut.loaded.error)
            assertTrue(sut.loaded.isSaved)
        }

    @Test
    fun `given a tap during a save that fails, when saving again, then the child shown is the one stored`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val sut =
                page { child, photo ->
                    if (!gate.isCompleted) {
                        gate.await()
                        throw IOException()
                    }
                    saved += child to photo
                }
            sut.selectChild(nikos.id)
            sut.save()
            runCurrent()
            sut.selectChild(lena.id)
            gate.complete(Unit)
            runCurrent()
            assertEquals(nikos.id, sut.loaded.selectedID)

            sut.save()
            runCurrent()

            assertEquals(listOf<Pair<UUID?, Boolean>>(nikos.id to true), saved)
        }

    @Test
    fun `given a save under way, when the page closes, then the save finishes`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val scope = childScope()
            val sut =
                page(scope = scope) { child, photo ->
                    gate.await()
                    saved += child to photo
                }
            sut.save()
            runCurrent()

            scope.cancel()
            gate.complete(Unit)
            runCurrent()

            assertEquals(1, saved.size)
        }
}
