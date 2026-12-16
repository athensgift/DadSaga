package app.dadsaga.presentation.family

import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.ChildLook
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.shared.childFeatures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * iOS's suite "FamilyViewModel: removed children": listed by name, brought back or deleted for good at once, after a
 * calm question that shows no counts (ADR-0065 §4, ADR-0108 §8). iOS's case of a link closing the question waits for
 * links (3.2).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FamilyRemovedChildrenTests {
    private val lena = Child(name = "Λένα", birthDay = null)
    private val iris = Child(name = "Ίρις", birthDay = null)
    private val nikos = Child(name = "Νίκος", birthDay = null)
    private val update = SpyUpdateFamily()

    /** Λένα, then Ίρις removed, then Νίκος: the order the dad entered them. */
    private fun family() = FakeFamily(listOf(lena to false, iris to true, nikos to false))

    private fun four() = (1..4).map { Child(name = "Παιδί $it", birthDay = null) to false }

    private fun TestScope.sut(
        family: FakeFamily,
        savesToFamily: Boolean = false,
    ): FamilyViewModel =
        myFamily(
            getFamily = family,
            update = if (savesToFamily) family else update,
            bringBack = family.bringBack,
            deleteForGood = family.deleteForGood,
        )

    @Test
    fun `given a removed child, when My family opens, then they are listed by name, apart from the family`() =
        runTest {
            val sut = sut(family())

            assertEquals(listOf("Ίρις"), sut.form.removed.map { it.name })
            assertEquals(listOf("Λένα", "Νίκος"), sut.names)
            assertTrue(sut.form.canBringBack)
        }

    @Test
    fun `given no removed child, when My family opens, then nothing is listed`() =
        runTest {
            val sut = sut(FakeFamily(listOf(lena to false)))

            assertTrue(sut.form.removed.isEmpty())
        }

    @Test
    fun `given a removed child, when brought back, then they are in their place and nothing is left unsaved`() =
        runTest {
            val sut = sut(family())

            sut.bringBack(iris.id)
            runCurrent()

            assertEquals(listOf("Λένα", "Ίρις", "Νίκος"), sut.names)
            assertTrue(sut.form.removed.isEmpty())
            assertFalse(sut.form.hasUnsavedChanges)
        }

    @Test
    fun `given an unsaved rename, when a child is brought back, then it stays unsaved and Save sends only it`() =
        runTest {
            val sut = sut(family())
            sut.setName(nikos.id, "Νικόλας")

            sut.bringBack(iris.id)
            runCurrent()

            assertEquals(listOf("Λένα", "Ίρις", "Νικόλας"), sut.names)
            assertTrue(sut.form.hasUnsavedChanges)
            sut.save()
            runCurrent()
            val edit = update.saved!!
            assertEquals(listOf(nikos.id), edit.changed.map { it.child.id })
            assertEquals(setOf(ChildField.NAME), edit.changed.first().fields)
            assertTrue(edit.added.isEmpty())
            assertTrue(edit.removedIDs.isEmpty())
        }

    @Test
    fun `given four in the family, when the page opens, then no one can be brought back and a line says why`() =
        runTest {
            val sut = sut(FakeFamily(four() + (iris to true)))

            assertTrue(sut.form.isFamilyFull)
            assertFalse(sut.form.canBringBack)
            sut.bringBack(iris.id)
            runCurrent()
            assertEquals(listOf(iris.id), sut.form.removed.map { it.id })
        }

    @Test
    fun `given a removed child, when asked to delete them for good, then the question names them, no counts`() =
        runTest {
            val sut = sut(family())

            sut.requestDeletion(iris.id)

            val prompt = sut.form.deletion!!
            val name = LocalizedText.Verbatim("Ίρις")
            assertEquals(iris.id, prompt.id)
            assertEquals(Strings.deleteNamedForGoodQuestion(name), prompt.title)
            // The name is the one argument: no figure of what goes.
            assertEquals(Strings.removeChildWarning(name), prompt.message)
            assertEquals(
                Strings.bringBackNamed(name),
                sut.form.removed
                    .single()
                    .bringBackLabel,
            )
            assertEquals(
                Strings.deleteNamedForGood(name),
                sut.form.removed
                    .single()
                    .deleteLabel,
            )
        }

    @Test
    fun `given the question, when cancelled, then nothing is deleted, and when confirmed, then the child is gone`() =
        runTest {
            val family = family()
            val sut = sut(family)

            sut.requestDeletion(iris.id)
            sut.cancelDeletion()
            assertNull(sut.form.deletion)
            assertEquals(listOf(iris.id), sut.form.removed.map { it.id })

            sut.requestDeletion(iris.id)
            sut.confirmDeletion(iris.id)
            runCurrent()

            assertNull(sut.form.deletion)
            assertTrue(sut.form.removed.isEmpty())
            assertEquals(listOf("Λένα", "Νίκος"), sut.names)
            assertEquals(listOf(iris.id), family.deletedForGood)
        }

    @Test
    fun `given the store fails, when bringing back or deleting for good, then an error shows and nothing changes`() =
        runTest {
            val family = family()
            val sut = sut(family)
            family.fails = true

            sut.bringBack(iris.id)
            runCurrent()
            assertEquals(Strings.saveFailed, sut.form.error)
            sut.confirmDeletion(iris.id)
            runCurrent()

            assertEquals(Strings.deleteFailed, sut.form.error)
            assertEquals(listOf(iris.id), sut.form.removed.map { it.id })
            assertEquals(listOf("Λένα", "Νίκος"), sut.names)
            assertFalse(sut.form.isSaving)
        }

    @Test
    fun `given four stored and one removed unsaved, when the page shows, then no one can be brought back yet`() =
        runTest {
            val sut = sut(FakeFamily(four() + (iris to true)))

            sut.removeChild(sut.form.children[0].id)

            assertTrue(sut.form.canAddChild)
            assertTrue(sut.form.isFamilyFull)
            assertFalse(sut.form.canBringBack)
        }

    @Test
    fun `given a removal, a new child and the partner unsaved, when a child is brought back, then all stay pending`() =
        runTest {
            val sut = sut(family())
            sut.removeChild(lena.id)
            sut.addChild()
            sut.setName(sut.form.children[1].id, "Άρης")
            sut.setHasPartner(false)

            sut.bringBack(iris.id)
            runCurrent()

            assertEquals(listOf("Ίρις", "Νίκος", "Άρης"), sut.names)
            assertFalse(sut.form.hasPartner)
            sut.save()
            runCurrent()
            val edit = update.saved!!
            assertEquals(setOf(lena.id), edit.removedIDs)
            assertEquals(listOf("Άρης"), edit.added.map { it.name })
            assertEquals(false, edit.hasPartner)
            assertTrue(edit.changed.isEmpty())
        }

    @Test
    fun `given an act under way, when Save, the other act or the question is tried, then each waits for it`() =
        runTest {
            val family = family()
            val sut = sut(family)
            sut.setName(lena.id, "Λενιώ")
            val gate = family.holdNext()
            sut.bringBack(iris.id)
            runCurrent()
            assertTrue(sut.form.isSaving)

            assertFalse(sut.form.canSave)
            assertFalse(sut.form.canBringBack)
            sut.save()
            sut.requestDeletion(iris.id)
            assertNull(sut.form.deletion)
            sut.confirmDeletion(iris.id)
            gate.complete(Unit)
            runCurrent()

            assertTrue(family.deletedForGood.isEmpty())
            assertNull(update.saved)
            assertEquals(listOf("Λενιώ", "Ίρις", "Νίκος"), sut.names)
        }

    @Test
    fun `given a delete for good done, when the family can't be read again, then the row goes and the error says so`() =
        runTest {
            val family = family()
            val sut = sut(family)
            family.failsReading = true

            sut.confirmDeletion(iris.id)
            runCurrent()

            assertEquals(listOf(iris.id), family.deletedForGood)
            assertTrue(sut.form.removed.isEmpty())
            assertEquals(Strings.yourFamilyFailedToLoad, sut.form.error)
        }

    @Test
    fun `given a removal saved while the dad edits, when the save ends, then the page lists the child as removed`() =
        runTest {
            val family = family()
            val sut = sut(family, savesToFamily = true)
            sut.removeChild(nikos.id)
            val gate = family.holdNext()
            sut.save()
            runCurrent()
            assertTrue(sut.form.isSaving)

            sut.setName(lena.id, "Λενιώ")
            gate.complete(Unit)
            runCurrent()

            assertEquals(listOf("Ίρις", "Νίκος"), sut.form.removed.map { it.name })
            assertTrue(sut.form.hasUnsavedChanges)
        }

    @Test
    fun `given a removed child with a look, when brought back, then they have it, and another's unsaved look stays`() =
        runTest {
            val look =
                ChildLook(
                    ChildLook.Hair.PIGTAILS,
                    ChildLook.HairColor.DARK_BLOND,
                    ChildLook.Accessory.OFF,
                    ChildLook.Glasses.SQUARE,
                )
            val birthDay = HomeStub.todayDay.addingMonths(-40)
            val mara = Child(name = "Μάρα", birthDay = birthDay, look = look)
            val petros = Child(name = "Πέτρος", birthDay = birthDay)
            val sut = sut(FakeFamily(listOf(mara to true, petros to false)))
            sut.selectLookOption(petros.id, "childHair", "afro")

            sut.bringBack(mara.id)
            runCurrent()

            assertEquals(
                listOf(look.childFeatures, ChildLook(hair = ChildLook.Hair.AFRO).childFeatures),
                sut.form.children.map { it.features },
            )
            assertTrue(sut.form.hasUnsavedChanges)
            sut.save()
            runCurrent()
            val changed = update.saved!!.changed
            assertEquals(listOf(petros.id), changed.map { it.child.id })
            assertEquals(listOf(setOf(ChildField.HAIR)), changed.map { it.fields })
        }
}
