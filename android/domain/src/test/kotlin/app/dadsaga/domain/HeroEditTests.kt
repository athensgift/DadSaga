package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** `HeroEdit.appliedTo`, which no Swift suite tests: `NONE` is a part set, `null` a part left as stored. */
class HeroEditTests {
    private val lena = Child(name = "Λένα", birthDay = day(2025, 3, 1))

    @Test
    fun `given a hero edit, when applied, then only the parts it sets change, and NONE is a part set`() {
        val stored =
            PlayerProfile(id = testDad, children = listOf(lena), heroClassID = "h1", dadSkinTone = SkinTone.DARK)

        val result = HeroEdit(beard = DadAppearance.Beard.NONE).appliedTo(stored)

        assertEquals(DadAppearance.Beard.NONE, result.dadAppearance.beard)
        assertEquals(stored.copy(dadAppearance = stored.dadAppearance.copy(beard = DadAppearance.Beard.NONE)), result)
        assertEquals(stored, HeroEdit().appliedTo(stored))
        assertTrue(HeroEdit().isEmpty && !HeroEdit(glasses = DadAppearance.Glasses.HEROS).isEmpty)
    }
}
