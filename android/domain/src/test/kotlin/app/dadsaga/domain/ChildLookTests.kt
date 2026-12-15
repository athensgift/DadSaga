package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** The Swift core's `ChildLookTests` (ADR-0131 §2). */
class ChildLookTests {
    @Test
    fun `given a child, when nothing is chosen, then every part is null, and no accessory by choice is not the same`() {
        val look = Child(name = "Λένα", birthDay = null).look

        assertEquals(ChildLook(hair = null, hairColor = null, accessory = null, glasses = null), look)
        assertNotEquals(look, ChildLook(accessory = ChildLook.Accessory.OFF))
        assertEquals("none", ChildLook.Accessory.OFF.rawValue)
    }

    /** Stored as these strings from 1.1 on (ADR-0131 §2). */
    @Test
    fun `given each option, then it is stored under its own string`() {
        assertEquals(
            listOf("little", "short", "curly", "afro", "long", "ponytail", "pigtails", "braids"),
            ChildLook.Hair.entries.map { it.rawValue },
        )
        assertEquals(
            listOf("black", "brown", "darkBlond", "blond", "red"),
            ChildLook.HairColor.entries.map { it.rawValue },
        )
        assertEquals(listOf("none", "bow", "clip", "headband"), ChildLook.Accessory.entries.map { it.rawValue })
        assertEquals(listOf("round", "square"), ChildLook.Glasses.entries.map { it.rawValue })
    }

    /** "Not chosen" is no option, but for the glasses: a child wears none until a pair is chosen (ADR-0131 §3). */
    @Test
    fun `given a child's parts, when listing their options, then every one is there, and the glasses have none too`() {
        assertEquals(
            listOf("little", "short", "curly", "afro", "long", "ponytail", "pigtails", "braids"),
            LookPart.Child(ChildLook.Part.HAIR).optionIDs,
        )
        assertEquals(
            listOf("black", "brown", "darkBlond", "blond", "red"),
            LookPart.Child(ChildLook.Part.HAIR_COLOR).optionIDs,
        )
        assertEquals(
            listOf("none", "bow", "clip", "headband"),
            LookPart.Child(ChildLook.Part.ACCESSORY).optionIDs,
        )
        assertEquals(listOf("none", "round", "square"), LookPart.Child(ChildLook.Part.GLASSES).optionIDs)
    }

    @Test
    fun `given the eight parts, when read by the content's names, then a child's are apart from the dad's`() {
        val names =
            listOf(
                "hair",
                "hairColor",
                "beard",
                "glasses",
                "childHair",
                "childHairColor",
                "childAccessory",
                "childGlasses",
            )
        assertEquals(names, LookPart.entries.map { it.rawValue })
        assertEquals(LookPart.entries, names.map(LookPart::of))
        assertNull(LookPart.of("childBeard"))
    }
}
