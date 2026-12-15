package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The Swift core's `FamilyEditTests`: what "My family" sends, the difference from what it showed (ADR-0065 §4, §8). */
class FamilyEditTests {
    private val lena = Child(name = "Λένα", birthDay = day(2025, 3, 1), gender = Gender.GIRL, skinTone = SkinTone.LIGHT)
    private val nikos = Child(name = "Νίκος", birthDay = null)

    private fun renamed(
        child: Child,
        name: String,
    ): Child = child.copy(name = name)

    @Test
    fun `given the same family shown and saved, then the edit is empty`() {
        val edit = FamilyEdit.of(listOf(lena, nikos), true, listOf(lena, nikos), true)
        assertTrue(edit.isEmpty)
        assertEquals(FamilyEdit(), edit)
    }

    @Test
    fun `given one child renamed, then only that child changes, and only its name`() {
        val edit = FamilyEdit.of(listOf(lena, nikos), true, listOf(renamed(lena, "Ελένη"), nikos), true)
        assertEquals(listOf(ChildEdit(renamed(lena, "Ελένη"), setOf(ChildField.NAME))), edit.changed)
        assertTrue(edit.added.isEmpty() && edit.removedIDs.isEmpty() && edit.hasPartner == null)
    }

    @Test
    fun `given one part of a look chosen, or set back, then only that part changes, and applies alone`() {
        val chosen =
            ChildLook(
                ChildLook.Hair.LONG,
                ChildLook.HairColor.BLOND,
                ChildLook.Accessory.CLIP,
                ChildLook.Glasses.ROUND,
            )
        val parts =
            listOf(
                Triple(ChildField.HAIR, ChildLook(hair = chosen.hair), chosen.copy(hair = null)),
                Triple(ChildField.HAIR_COLOR, ChildLook(hairColor = chosen.hairColor), chosen.copy(hairColor = null)),
                Triple(ChildField.ACCESSORY, ChildLook(accessory = chosen.accessory), chosen.copy(accessory = null)),
                Triple(ChildField.GLASSES, ChildLook(glasses = chosen.glasses), chosen.copy(glasses = null)),
            )
        val styled = lena.copy(look = chosen)
        for ((field, only, without) in parts) {
            val set = FamilyEdit.of(listOf(lena), true, listOf(lena.copy(look = only)), true)
            assertEquals(listOf(setOf(field)), set.changed.map { it.fields })
            assertEquals(listOf(only), set.appliedTo(listOf(lena)).map { it.look })

            val cleared = FamilyEdit.of(listOf(styled), true, listOf(lena.copy(look = without)), true)
            assertEquals(listOf(setOf(field)), cleared.changed.map { it.fields })
            assertEquals(listOf(without), cleared.appliedTo(listOf(styled)).map { it.look })
        }
    }

    @Test
    fun `given a birth day set on a child not born, and one cleared, then only birthDay changes for each`() {
        val born = nikos.copy(birthDay = day(2026, 11, 1))
        val notBorn = lena.copy(birthDay = null)
        val edit = FamilyEdit.of(listOf(lena, nikos), true, listOf(notBorn, born), true)
        assertEquals(listOf(setOf(ChildField.BIRTH_DAY), setOf(ChildField.BIRTH_DAY)), edit.changed.map { it.fields })
        assertEquals(listOf(null, day(2026, 11, 1)), edit.changed.map { it.child.birthDay })
    }

    @Test
    fun `given gender and skin tone changed, then just those two fields`() {
        val changed = nikos.copy(gender = Gender.GIRL, skinTone = SkinTone.DARK)
        val edit = FamilyEdit.of(listOf(nikos), true, listOf(changed), true)
        assertEquals(setOf(ChildField.GENDER, ChildField.SKIN_TONE), edit.changed.first().fields)
    }

    @Test
    fun `given a child added, one removed and the partner answer changed, then the edit says so`() {
        val iris = Child(name = "Ίρις", birthDay = null)
        val edit = FamilyEdit.of(listOf(lena, nikos), true, listOf(lena, iris), false)
        assertEquals(listOf(iris), edit.added)
        assertEquals(setOf(nikos.id), edit.removedIDs)
        assertTrue(edit.changed.isEmpty())
        assertEquals(false, edit.hasPartner)
        val back = FamilyEdit.of(listOf(lena), false, listOf(lena), false)
        assertNull(back.hasPartner)
    }

    @Test
    fun `given the family changed since the editor opened, when applied, then theirs stay and mine land`() {
        // The partner added Ίρις and renamed Νίκος meanwhile; I renamed Λένα.
        val iris = Child(name = "Ίρις", birthDay = null)
        val now = listOf(lena, renamed(nikos, "Νικόλας"), iris)
        val mine = FamilyEdit.of(listOf(lena, nikos), true, listOf(renamed(lena, "Ελένη"), nikos), true)
        assertEquals(listOf("Ελένη", "Νικόλας", "Ίρις"), mine.appliedTo(now).map { it.name })
    }

    @Test
    fun `given a change to a child gone and an added id already there, when applied, then neither lands twice`() {
        val edit =
            FamilyEdit(
                added = listOf(lena),
                changed = listOf(ChildEdit(renamed(nikos, "Νικόλας"), setOf(ChildField.NAME))),
            )
        assertEquals(listOf(lena), edit.appliedTo(listOf(lena)))
    }

    @Test
    fun `given a change of one field, when applied, then the other fields keep what is stored`() {
        val mine = lena.copy(name = "Ελένη", skinTone = SkinTone.DARK)
        val stored = lena.copy(gender = Gender.BOY)
        val edit = FamilyEdit(changed = listOf(ChildEdit(mine, setOf(ChildField.NAME))))
        val result = edit.appliedTo(listOf(stored))
        assertEquals("Ελένη", result.first().name)
        assertEquals(SkinTone.LIGHT, result.first().skinTone)
        assertEquals(Gender.BOY, result.first().gender)
    }

    @Test
    fun `given a duplicated id in what was shown, when finding the edit, then the first is the one compared`() {
        val edit = FamilyEdit.of(listOf(lena, renamed(lena, "Ελένη")), true, listOf(renamed(lena, "Ελένη")), true)
        assertEquals(listOf(setOf(ChildField.NAME)), edit.changed.map { it.fields })
    }

    @Test
    fun `given a name shown as NFC and saved as NFD, when finding the edit, then the name is not a change`() {
        val nfc = Child(name = "\u038Aρις", birthDay = null)
        val nfd = nfc.copy(name = "\u0399\u0301ρις", gender = Gender.GIRL)

        assertTrue(FamilyEdit.of(listOf(nfc), true, listOf(nfc.copy(name = nfd.name)), true).isEmpty)
        val changed = FamilyEdit.of(listOf(nfc), true, listOf(nfd), true).changed
        assertEquals(listOf(setOf(ChildField.GENDER)), changed.map(ChildEdit::fields))
    }
}
