package app.dadsaga.presentation.shared

import app.dadsaga.presentation.onboarding.childScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * What holds a link back, and the moments that let it go (ADR-0050), iOS's `UnsavedWorkTests`. Its cases of a view's
 * registration are the view models' here: `HomeLinkTests`, `TimelineLinkTests` and `SettingsLinkTests`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UnsavedWorkTests {
    private val sut = UnsavedWork()

    /** Whether anything is held, each time that is told, from now. */
    private fun TestScope.watched(): List<Boolean> {
        val values = mutableListOf<Boolean>()
        childScope().launch { sut.held.collect { values += it.isNotEmpty() } }
        runCurrent()
        return values
    }

    @Test
    fun `given two open editors, when one has changes and then the other, then work is held until both have none`() {
        assertTrue(sut.held.value.isEmpty())

        sut.set(UnsavedScope.HOME, true)
        sut.set(UnsavedScope.FAMILY, true)
        sut.set(UnsavedScope.HOME, false)
        assertTrue(sut.held.value.isNotEmpty())
        assertEquals(setOf(UnsavedScope.FAMILY), sut.held.value)
        assertFalse(UnsavedScope.HOME in sut.held.value)

        sut.set(UnsavedScope.FAMILY, false)
        assertTrue(sut.held.value.isEmpty())
    }

    @Test
    fun `given editors holding in two places, when endAll, then nothing is held, released once`() =
        runTest {
            sut.set(UnsavedScope.FAMILY, true)
            sut.set(UnsavedScope.TIMELINE, true)
            val values = watched()

            sut.endAll()
            runCurrent()

            assertTrue(sut.held.value.isEmpty())
            assertEquals(listOf(true, false), values)
        }

    @Test
    fun `given two editors holding, when they let go one by one, then the release is reported once, at the last`() =
        runTest {
            sut.set(UnsavedScope.HOME, true)
            sut.set(UnsavedScope.FAMILY, true)
            val values = watched()

            sut.set(UnsavedScope.HOME, false)
            runCurrent()
            assertEquals(listOf(true, true), values)
            sut.set(UnsavedScope.FAMILY, false)
            runCurrent()
            sut.set(UnsavedScope.FAMILY, false)
            runCurrent()
            assertEquals(listOf(true, true, false), values)
        }

    @Test
    fun `given a tab followed, when its state changes, then so does its hold, until its owner ends`() =
        runTest {
            val state = MutableStateFlow(false)
            val owner = childScope()
            sut.follow(UnsavedScope.TIMELINE, state, owner)
            state.value = true
            runCurrent()
            assertEquals(setOf(UnsavedScope.TIMELINE), sut.held.value)
            state.value = false
            runCurrent()
            assertTrue(sut.held.value.isEmpty())

            owner.cancel()
            state.value = true
            runCurrent()
            assertTrue(sut.held.value.isEmpty())
        }
}
