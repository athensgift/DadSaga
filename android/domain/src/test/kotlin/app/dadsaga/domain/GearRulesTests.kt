package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The Swift core's `GearRulesTests`: what the hero wears, one item per slot (ADR-0055 §4). */
class GearRulesTests {
    private val gear =
        listOf(
            GearItem("cloth", Skill.CARE, "burpCloth", text),
            GearItem("gold", Skill.CARE, "burpClothGold", text),
            GearItem("mug", Skill.PATIENCE, "mug", text),
            GearItem("new", Skill.PLAY, "duck", text),
        )

    @Test
    fun `given nothing earned, when equipping, then the hero carries nothing`() {
        assertTrue(GearRules.equipped(emptyList()).isEmpty())
    }

    @Test
    fun `given two care items and a mug, when equipping, then the best of each slot is carried`() {
        assertEquals(listOf("gold", "mug"), GearRules.equipped(gear.take(3)).map { it.id })
    }

    @Test
    fun `given wardrobe choices, when equipping, then a chosen item, nothing, or the best are worn per slot`() {
        val earned = gear.take(3)
        val outfit = Outfit(mapOf(Skill.CARE to OutfitChoice.Item("cloth"), Skill.PATIENCE to OutfitChoice.Hidden))
        val automatic = Outfit(mapOf(Skill.CARE to OutfitChoice.Automatic))

        assertEquals(listOf("cloth"), GearRules.equipped(earned, outfit).map { it.id })
        assertEquals(listOf("gold", "mug"), GearRules.equipped(earned, automatic).map { it.id })
    }

    @Test
    fun `given a chosen item that is not earned, when equipping, then the best earned item is worn instead`() {
        val outfit = Outfit(mapOf(Skill.CARE to OutfitChoice.Item("gold")))

        assertEquals(listOf("cloth"), GearRules.equipped(listOf(gear[0]), outfit).map { it.id })
    }
}
