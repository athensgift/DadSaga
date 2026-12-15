package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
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
}
