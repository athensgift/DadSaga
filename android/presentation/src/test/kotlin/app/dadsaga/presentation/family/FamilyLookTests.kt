package app.dadsaga.presentation.family

import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.ChildLook
import app.dadsaga.heroart.ChildFeatures
import app.dadsaga.heroart.ChildGender
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.shared.ChildLookSection
import app.dadsaga.presentation.shared.LookRow
import app.dadsaga.presentation.shared.childFeatures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

/** iOS's `FamilyLookTests`: a child's look on "My family", the one place it is chosen (ADR-0131 §2, §8). */
@OptIn(ExperimentalCoroutinesApi::class)
class FamilyLookTests {
    private val update = SpyUpdateFamily()

    /** Νίκος at [months] months, not born yet with `null`, with [look]. */
    private fun TestScope.sut(
        months: Int?,
        look: ChildLook = ChildLook(),
    ): FamilyViewModel {
        val niko = Child(name = "Νίκος", birthDay = months?.let { HomeStub.todayDay.addingMonths(-it) }, look = look)
        return myFamily(StubGetFamily(HomeStub.profile.copy(children = listOf(niko))), update)
    }

    private fun FamilyViewModel.section(index: Int = 0): ChildLookSection =
        checkNotNull(form.children[index].look) { "No look to choose" }

    private fun FamilyViewModel.row(part: String): LookRow = section().rows.first { it.part == part }

    private fun FamilyViewModel.optionIDs(part: String): List<String> = row(part).options.map { it.id }

    private fun FamilyViewModel.select(
        option: String,
        part: String,
        index: Int = 0,
    ) = selectLookOption(form.children[index].id, part, option)

    @Test
    fun `given a child with nothing chosen, when opening the look, then four menus, each on what isn't chosen`() =
        runTest {
            val rows = sut(months = 40).section().rows

            assertEquals(
                listOf(Strings.hair, Strings.hairColour, Strings.hairAccessory, Strings.glasses),
                rows.map { it.title },
            )
            assertEquals(listOf("automatic", "automatic", "automatic", "none"), rows.map { it.selectedID })
        }

    @Test
    fun `given each menu, then Automatic comes first in all but the glasses', apart from the accessory's None`() =
        runTest {
            val sut = sut(months = 40)

            assertEquals(listOf("automatic") + ChildLook.optionIDs(ChildLook.Part.HAIR), sut.optionIDs("childHair"))
            assertEquals(
                listOf("automatic") + ChildLook.optionIDs(ChildLook.Part.HAIR_COLOR),
                sut.optionIDs("childHairColor"),
            )
            assertEquals(listOf("none", "round", "square"), sut.optionIDs("childGlasses"))
            assertEquals(listOf("automatic", "none", "bow", "clip", "headband"), sut.optionIDs("childAccessory"))
            assertEquals(
                listOf(Strings.automatic, LocalizedText.Bilingual("el-childAccessory-none", "none")),
                sut
                    .row("childAccessory")
                    .options
                    .take(2)
                    .map { it.title },
            )
        }

    @Test
    fun `given a child's age, when opening the hair menu, then a baby is offered three styles, an older one all`() =
        runTest {
            for ((months, isBaby) in listOf(0 to true, 11 to true, 12 to false, 40 to false, 80 to false)) {
                val styles =
                    if (isBaby) listOf("little", "short", "curly") else ChildLook.optionIDs(ChildLook.Part.HAIR)

                assertEquals(listOf("automatic") + styles, sut(months).optionIDs("childHair"), "$months months")
            }
        }

    @Test
    fun `given a boy and a girl of each age, when opening the look, then both are offered the same`() =
        runTest {
            for (months in listOf(3, 20, 40, 80)) {
                val sut = sut(months)
                val boys = sut.section()

                sut.setGender(sut.form.children[0].id, ChildGender.GIRL)

                assertEquals(ChildGender.GIRL, sut.form.children[0].gender)
                assertEquals(boys, sut.section(), "$months months")
            }
        }

    @Test
    fun `given each hair style, when asked whether a baby is offered it, then the answer is what is drawn on one`() =
        runTest {
            val offered = sut(months = 3).optionIDs("childHair")

            for (hair in ChildLook.Hair.entries) {
                val drawn = ChildLook(hair = hair).childFeatures.hair
                assertEquals(drawn in ChildFeatures.Hair.OF_A_BABY, hair.rawValue in offered, "$hair")
            }
        }

    @Test
    fun `given a baby stored with braids, when opening the look, then the menu marks them and nothing is unsaved`() =
        runTest {
            val sut = sut(months = 3, look = ChildLook(hair = ChildLook.Hair.BRAIDS))

            assertEquals("braids", sut.row("childHair").selectedID)
            assertEquals(listOf("automatic", "little", "short", "curly", "braids"), sut.optionIDs("childHair"))
            assertFalse(sut.form.hasUnsavedChanges)
        }

    @Test
    fun `given a child, when an option is chosen, then it shows, is unsaved work, and only that field is sent`() =
        runTest {
            val choices =
                listOf(
                    Triple("childHair" to "curly", ChildField.HAIR, ChildLook(hair = ChildLook.Hair.CURLY)),
                    Triple(
                        "childHairColor" to "red",
                        ChildField.HAIR_COLOR,
                        ChildLook(hairColor = ChildLook.HairColor.RED),
                    ),
                    Triple(
                        "childAccessory" to "none",
                        ChildField.ACCESSORY,
                        ChildLook(accessory = ChildLook.Accessory.OFF),
                    ),
                    Triple("childGlasses" to "round", ChildField.GLASSES, ChildLook(glasses = ChildLook.Glasses.ROUND)),
                )
            for ((choice, field, look) in choices) {
                val (part, option) = choice
                val sent = update.saved
                val sut = sut(months = 40)

                sut.select(option, part)
                runCurrent()

                assertEquals(option, sut.row(part).selectedID)
                assertEquals(look.childFeatures, sut.form.children[0].features)
                assertTrue(sut.form.hasUnsavedChanges)
                assertEquals(sent, update.saved, "Nothing is sent before Save")
                sut.save()
                runCurrent()
                val change = update.saved!!.changed.single()
                assertEquals(setOf(field), change.fields)
                assertEquals(look, change.child.look)
                assertFalse(sut.form.hasUnsavedChanges)
            }
        }

    @Test
    fun `given a child with every part chosen, when each goes back, then nothing is chosen any more`() =
        runTest {
            val look =
                ChildLook(
                    ChildLook.Hair.AFRO,
                    ChildLook.HairColor.BLACK,
                    ChildLook.Accessory.OFF,
                    ChildLook.Glasses.SQUARE,
                )
            val sut = sut(months = 40, look = look)

            for (part in listOf("childHair", "childHairColor", "childAccessory")) sut.select("automatic", part)
            sut.select("none", "childGlasses")

            assertEquals(ChildFeatures.STANDARD, sut.form.children[0].features)
            sut.save()
            runCurrent()
            val change = update.saved!!.changed.single()
            assertEquals(
                setOf(ChildField.HAIR, ChildField.HAIR_COLOR, ChildField.ACCESSORY, ChildField.GLASSES),
                change.fields,
            )
            assertEquals(ChildLook(), change.child.look)
        }

    @Test
    fun `given a child, when picking what is marked or an option that isn't offered, then nothing is unsaved`() =
        runTest {
            val sut = sut(months = 3)

            for (row in sut.section().rows) {
                sut.select(row.selectedID, row.part)
                sut.select("mohawk", row.part)
            }
            sut.select("braids", "childHair")
            sut.select("automatic", "childGlasses")
            sut.select("short", "hair")
            sut.selectLookOption(UUID.randomUUID(), "childHair", "short")

            assertFalse(sut.form.hasUnsavedChanges)
        }

    @Test
    fun `given two children, when one's hair is chosen, then the other's look stays`() =
        runTest {
            val sut = myFamily(StubGetFamily(HomeStub.family), update)

            sut.select("curly", "childHair", index = 1)

            assertEquals(listOf(null, ChildFeatures.Hair.CURLY), sut.form.children.map { it.features.hair })
            sut.save()
            runCurrent()
            assertEquals(listOf(HomeStub.eleni.id), update.saved!!.changed.map { it.child.id })
        }

    @Test
    fun `given a chosen look, when saving fails, then the page keeps it unsaved, and trying again sends it`() =
        runTest {
            val sut = sut(months = 40)
            sut.select("headband", "childAccessory")
            update.failNext = true

            sut.save()
            runCurrent()

            assertEquals(Strings.saveFailed, sut.form.error)
            assertEquals("headband", sut.row("childAccessory").selectedID)
            assertTrue(sut.form.hasUnsavedChanges)
            sut.save()
            runCurrent()
            assertEquals(
                ChildLook(accessory = ChildLook.Accessory.HEADBAND),
                update.saved!!
                    .changed
                    .single()
                    .child.look,
            )
        }

    @Test
    fun `given a child not born yet, then there is no look to choose until they are born`() =
        runTest {
            val sut = sut(months = null)
            assertNull(sut.form.children[0].look)
            sut.select("short", "childHair")
            assertFalse(sut.form.hasUnsavedChanges)

            sut.setBorn(sut.form.children[0].id, true)

            assertEquals("automatic", sut.row("childHair").selectedID)
        }

    @Test
    fun `given a child just added, when their hair is chosen and saved, then they are added with it`() =
        runTest {
            val sut = sut(months = 40)
            sut.addChild()
            sut.setName(sut.form.children[1].id, "Ελένη")

            sut.select("curly", "childHair", index = 1)
            sut.save()
            runCurrent()

            assertEquals(listOf(ChildLook(hair = ChildLook.Hair.CURLY)), update.saved!!.added.map { it.look })
        }
}
