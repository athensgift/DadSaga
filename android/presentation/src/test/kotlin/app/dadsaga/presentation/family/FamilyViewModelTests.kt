package app.dadsaga.presentation.family

import app.dadsaga.application.GetProfileUseCase
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.heroart.ChildFeatures
import app.dadsaga.heroart.ChildGender
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.onboarding.TestClock
import app.dadsaga.presentation.shared.childFeatures
import app.dadsaga.presentation.shared.localDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.ZoneOffset

/** iOS's suite `FamilyViewModel` (ADR-0108 §8). */
@OptIn(ExperimentalCoroutinesApi::class)
class FamilyViewModelTests {
    private val update = SpyUpdateFamily()
    private val family = GetProfileUseCase { HomeStub.family }

    @Test
    fun `given a stored family, when the page opens, then the children are loaded`() =
        runTest {
            val sut = myFamily(update = update)

            assertEquals(listOf("Νίκος"), sut.names)
            assertEquals(
                HomeStub.niko.id,
                sut.form.children
                    .first()
                    .id,
            )
        }

    @Test
    fun `given a family, when adding a child and saving, then the children keep their ids and the page closes`() =
        runTest {
            var closed = false
            val sut = myFamily(update = update, onClose = { closed = true })

            sut.addChild()
            assertFalse(sut.form.canSave)
            val added = sut.form.children[1].id
            sut.setName(added, "Ελένη")
            sut.setGender(added, ChildGender.GIRL)
            sut.save()
            runCurrent()

            assertTrue(closed)
            val edit = update.saved!!
            assertEquals(listOf("Ελένη"), edit.added.map { it.name })
            assertEquals(added, edit.added.first().id)
            assertEquals(app.dadsaga.domain.Gender.GIRL, edit.added.first().gender)
            assertTrue(edit.changed.isEmpty())
            assertTrue(edit.removedIDs.isEmpty())
        }

    @Test
    fun `given two children, when one is renamed and saved, then only that child's name is sent`() =
        runTest {
            val sut = myFamily(family, update)

            sut.setName(HomeStub.eleni.id, "Λένα")
            sut.save()
            runCurrent()

            val edit = update.saved!!
            assertEquals(listOf(HomeStub.eleni.id), edit.changed.map { it.child.id })
            assertEquals(setOf(ChildField.NAME), edit.changed.first().fields)
            assertTrue(edit.added.isEmpty())
            assertNull(edit.hasPartner)
        }

    @Test
    fun `given a child with a look, when only the name changes and is saved, then the look is neither sent nor lost`() =
        runTest {
            val look =
                ChildLook(
                    ChildLook.Hair.AFRO,
                    ChildLook.HairColor.RED,
                    ChildLook.Accessory.OFF,
                    ChildLook.Glasses.ROUND,
                )
            val styled = HomeStub.eleni.copy(look = look)
            val family = HomeStub.family.copy(children = listOf(HomeStub.niko, styled))
            val sut = myFamily({ family }, update)

            sut.setName(styled.id, "Λένα")
            sut.save()
            runCurrent()

            val change = update.saved!!.changed.single()
            assertEquals(setOf(ChildField.NAME), change.fields)
            assertEquals(look, change.child.look)
            assertEquals(
                listOf(ChildFeatures.STANDARD, look.childFeatures),
                sut.form.children.map { it.features },
            )
        }

    @Test
    fun `given two children, when one is removed and saved, then only its id is sent`() =
        runTest {
            val sut = myFamily(family, update)

            sut.removeChild(HomeStub.eleni.id)
            sut.save()
            runCurrent()

            assertEquals(FamilyEdit(removedIDs = setOf(HomeStub.eleni.id)), update.saved)
        }

    @Test
    fun `given a saved rename, when a second save changes the partner answer, then only that is sent`() =
        runTest {
            val sut = myFamily(update = update)
            sut.setName(HomeStub.niko.id, "Νικόλας")
            sut.save()
            runCurrent()

            sut.setHasPartner(!sut.form.hasPartner)
            sut.save()
            runCurrent()

            val edit = update.saved!!
            assertTrue(edit.changed.isEmpty())
            assertNotNull(edit.hasPartner)
        }

    @Test
    fun `given nothing changed, when saving, then an empty edit is sent and the page closes`() =
        runTest {
            var closed = false
            val sut = myFamily(update = update, onClose = { closed = true })

            sut.save()
            runCurrent()

            assertTrue(update.saved!!.isEmpty)
            assertTrue(closed)
        }

    @Test
    fun `given two children, when removing one, then the other stays and the last child cannot be removed`() =
        runTest {
            val sut = myFamily(family, update)

            sut.removeChild(HomeStub.eleni.id)
            sut.removeChild(HomeStub.niko.id)

            assertEquals(listOf("Νίκος"), sut.names)
        }

    @Test
    fun `given saving fails, when saving, then an error is shown and the page stays open`() =
        runTest {
            var closed = false
            val sut = myFamily(update = update, onClose = { closed = true })
            update.failNext = true

            sut.save()
            runCurrent()

            assertFalse(closed)
            assertEquals(Strings.saveFailed, sut.form.error)
        }

    @Test
    fun `given My family left open until the next day, when adding a child and saving, then today is the new day`() =
        runTest {
            val clock = TestClock(HomeStub.today)
            val sut = myFamily(update = update, clock = clock)

            clock.now = clock.now.plus(Duration.ofDays(1))
            val tomorrow = CalendarDay.of(clock.now, ZoneOffset.UTC)
            sut.screenStarted()
            assertEquals(tomorrow.localDate, sut.form.latestBirthDay)
            sut.addChild()
            assertEquals(
                tomorrow.localDate,
                sut.form.children
                    .last()
                    .birthDay,
            )
            sut.setName(sut.form.children[1].id, "Ελένη")
            sut.save()
            runCurrent()

            assertEquals(clock.now, update.savedOn)
        }

    @Test
    fun `given My family just opened, when nothing is touched, then leaving loses nothing`() =
        runTest {
            val sut = myFamily(update = update)

            assertFalse(sut.form.hasUnsavedChanges)
        }

    @Test
    fun `given My family open, when a name changes or a child is added, then leaving would lose it`() =
        runTest {
            val sut = myFamily(update = update)

            sut.setName(HomeStub.niko.id, "Νικόλας")
            assertTrue(sut.form.hasUnsavedChanges)

            sut.setName(HomeStub.niko.id, "Νίκος")
            assertFalse(sut.form.hasUnsavedChanges)

            sut.addChild()
            assertTrue(sut.form.hasUnsavedChanges)
        }

    @Test
    fun `given a changed family, when saving fails, then the changes stay unsaved, and when it works they don't`() =
        runTest {
            val sut = myFamily(update = update, onClose = {})
            sut.setName(HomeStub.niko.id, "Νικόλας")
            update.failNext = true

            sut.save()
            runCurrent()
            assertTrue(sut.form.hasUnsavedChanges)

            sut.save()
            runCurrent()
            assertFalse(sut.form.hasUnsavedChanges)
        }

    @Test
    fun `given a family saving, when a name is edited meanwhile, then that edit stays unsaved and the page open`() =
        runTest {
            var closed = false
            val sut = myFamily(update = update, onClose = { closed = true })
            sut.setName(HomeStub.niko.id, "Νικόλας")
            val gate = update.holdNext()
            sut.save()
            runCurrent()
            assertTrue(sut.form.isSaving)

            sut.setName(HomeStub.niko.id, "Νικολάκης")
            gate.complete(Unit)
            runCurrent()

            assertEquals(listOf("Νικόλας"), update.saved!!.changed.map { it.child.name })
            assertTrue(sut.form.hasUnsavedChanges)
            assertFalse(closed)
        }

    @Test
    fun `given a family whose save failed, when the dad tries again, then the old error goes while it saves`() =
        runTest {
            val sut = myFamily(update = update)
            sut.setName(HomeStub.niko.id, "Νικόλας")
            update.failNext = true
            sut.save()
            runCurrent()
            assertNotNull(sut.form.error)

            val gate = update.holdNext()
            sut.save()
            runCurrent()

            assertTrue(sut.form.isSaving)
            assertNull(sut.form.error)
            gate.complete(Unit)
            runCurrent()
        }

    @Test
    fun `given no profile, when the page opens, then it has failed and says so`() =
        runTest {
            val sut = myFamily(getProfile = { null }, update = update)

            assertEquals(FamilyViewState.Failed(Strings.noProfileFound), sut.state.value)
        }

    @Test
    fun `given unsaved changes, when going back, then the page asks first, and keeping on editing stays`() =
        runTest {
            var closed = 0
            val sut = myFamily(update = update, onClose = { closed += 1 })

            sut.goBack()
            assertEquals(1, closed)

            sut.setName(HomeStub.niko.id, "Νικόλας")
            sut.goBack()
            assertTrue(sut.form.isAskingToDiscard)
            assertEquals(1, closed)

            sut.keepEditing()
            assertFalse(sut.form.isAskingToDiscard)
            sut.goBack()
            sut.discard()
            assertEquals(2, closed)
        }

    @Test
    fun `given the question about unsaved changes, when saving from it, then it saves and the page closes`() =
        runTest {
            var closed = false
            val sut = myFamily(update = update, onClose = { closed = true })
            sut.setName(HomeStub.niko.id, "Νικόλας")
            sut.goBack()

            sut.save()
            runCurrent()

            assertFalse(sut.form.isAskingToDiscard)
            assertEquals(listOf("Νικόλας"), update.saved!!.changed.map { it.child.name })
            assertTrue(closed)
        }

    @Test
    fun `given a save under way, when going back, then nothing happens until it ends`() =
        runTest {
            var closed = false
            val sut = myFamily(update = update, onClose = { closed = true })
            sut.setName(HomeStub.niko.id, "Νικόλας")
            val gate = update.holdNext()
            sut.save()
            runCurrent()

            sut.goBack()

            assertFalse(closed)
            assertFalse(sut.form.isAskingToDiscard)
            gate.complete(Unit)
            runCurrent()
            assertTrue(closed)
        }
}
