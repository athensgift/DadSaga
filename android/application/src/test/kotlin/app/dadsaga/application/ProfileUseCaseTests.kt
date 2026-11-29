package app.dadsaga.application

import app.dadsaga.domain.Child
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** The Swift core's `ProfileUseCaseTests`, the read's one; the save and edit tests come with 2.1d. */
class ProfileUseCaseTests {
    @Test
    fun `Given no stored profile, when getting it, then nil is returned`() =
        runTest {
            assertNull(DefaultGetProfileUseCase(SpyProfileRepository()).execute())
        }

    /**
     * Kotlin only: without it a use case that always returns `null` would pass. 2.1d deletes it with
     * `savesValidProfile`, which reads back through the same use case.
     */
    @Test
    fun `Given a stored profile, when getting it, then it is the one stored`() =
        runTest {
            val stored = profile(listOf(Child(name = "Λένα", birthDay = null)))
            val repository = SpyProfileRepository().apply { seed(stored) }

            assertEquals(stored, DefaultGetProfileUseCase(repository).execute())
        }
}
