package app.dadsaga.presentation.shared

import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.Gender
import app.dadsaga.domain.SkinTone
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildGender
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import app.dadsaga.domain.LocalizedText as ContentText

/** The Domain's values as `:heroart` draws them (ADR-0097 §3), each mapping both ways. */
class AvatarLookTests {
    @Test
    fun `given each skin tone, when drawn and read back, then it is the tone of the same name`() {
        for (tone in SkinTone.entries) {
            assertEquals(tone.name, tone.avatarSkin.name)
            assertEquals(tone, tone.avatarSkin.skinTone)
        }
        assertEquals(AvatarSkin.entries.toList(), SkinTone.entries.map { it.avatarSkin })
    }

    @Test
    fun `given each gender, when drawn and read back, then it is the same`() {
        for (gender in Gender.entries) {
            assertEquals(gender, gender.childGender.gender)
        }
        assertEquals(ChildGender.entries.toList(), Gender.entries.map { it.childGender })
    }

    @Test
    fun `given each shipped look and an unknown one, when drawn, then each its own, the unknown Super Dad`() {
        val looks = listOf("hero", "cool", "strong", "smart", "chef", "fixer")

        assertEquals(HeroStyle.entries.toList(), looks.map(::heroStyle))
        assertEquals(HeroStyle.HERO, heroStyle("astronaut"))
        assertEquals(HeroStyle.HERO, heroStyle(null))
    }

    @Test
    fun `given every skin tone, when drawn without features, then the hair is the one saved`() {
        for (tone in SkinTone.entries) {
            assertEquals(DadAppearance.standard(tone).hairColor.name, tone.avatarSkin.naturalHair.name, tone.name)
        }
    }

    @Test
    fun `given the content's text, when shown, then it carries both languages`() {
        assertEquals(
            LocalizedText.Bilingual(el = "Γεια", en = "Hello"),
            ContentText(el = "Γεια", en = "Hello").bilingual(),
        )
    }
}
