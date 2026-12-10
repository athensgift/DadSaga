package app.dadsaga.presentation.shared

import app.dadsaga.application.HomeOverview
import app.dadsaga.presentation.home.HomeStores
import app.dadsaga.presentation.home.HomeStub
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Which child and world home shows, as the map and home share it (ADR-0106 §2). */
class HomeChoiceTests {
    private suspend fun overview(worldID: String? = null): HomeOverview =
        checkNotNull(HomeStores(HomeStub.family).overview().execute(null, worldID, HomeStub.today))

    @Test
    fun `given nothing chosen, when reading, then the first child in the current world`() {
        assertEquals(HomeChoice.Selection(null, null), HomeChoice().selection)
    }

    @Test
    fun `given a world shown, when choosing another child, then her current world, and the same child is no change`() =
        runTest {
            val sut = HomeChoice()
            sut.showWorld("w2", overview())

            assertTrue(sut.chooseChild(HomeStub.eleni.id))
            assertEquals(HomeChoice.Selection(HomeStub.eleni.id, null), sut.selection)
            assertFalse(sut.chooseChild(HomeStub.eleni.id))
        }

    @Test
    fun `given the map, when showing another world, the current one or an unknown one, then only the first counts`() =
        runTest {
            val overview = overview()
            val sut = HomeChoice()

            sut.showWorld("w2", overview)
            assertEquals(HomeChoice.Selection(HomeStub.niko.id, "w2"), sut.selection)
            sut.showWorld("w9", overview)
            assertEquals(HomeChoice.Selection(HomeStub.niko.id, "w2"), sut.selection)
            sut.showWorld("w1", overview)
            assertEquals(HomeChoice.Selection(HomeStub.niko.id, null), sut.selection)
        }

    @Test
    fun `given a read shown, when a later choice's read fails, then the choice goes back to what is shown`() =
        runTest {
            val sut = HomeChoice()
            sut.settle(overview("w2"))
            assertEquals(HomeChoice.Selection(HomeStub.niko.id, "w2"), sut.settled)

            sut.chooseChild(HomeStub.eleni.id)
            sut.revert()

            assertEquals(HomeChoice.Selection(HomeStub.niko.id, "w2"), sut.selection)
        }

    @Test
    fun `given a choice, when it changes, settles or stays, then its version moves on only when it changes`() =
        runTest {
            val overview = overview()
            val sut = HomeChoice()

            sut.settle(overview)
            assertEquals(0, sut.version)
            sut.chooseChild(HomeStub.eleni.id)
            assertEquals(1, sut.version)
            sut.revert()
            assertEquals(2, sut.version)
            sut.showWorld("w2", overview)
            assertEquals(3, sut.version)
            sut.showWorld("w2", overview)
            sut.revert()
            sut.revert()
            assertEquals(4, sut.version)
        }

    @Test
    fun `given a child settled, when the saga is gone, then the first child again and reads are dropped`() =
        runTest {
            val sut = HomeChoice()
            sut.chooseChild(HomeStub.eleni.id)
            sut.settle(overview())
            val before = sut.version

            sut.reset()

            assertEquals(HomeChoice.Selection(), sut.selection)
            assertEquals(HomeChoice.Selection(), sut.settled)
            assertEquals(before + 1, sut.version)
        }

    @Test
    fun `given a world shown, when a link names the same child, then their current world, and again is no change`() =
        runTest {
            val sut = HomeChoice()
            sut.showWorld("w2", overview())

            assertTrue(sut.openChild(HomeStub.niko.id))
            assertEquals(HomeChoice.Selection(HomeStub.niko.id, null), sut.selection)
            assertFalse(sut.openChild(HomeStub.niko.id))
        }
}
