package app.dadsaga.presentation.shared

import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.Gender
import app.dadsaga.domain.SkinTone
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildFeatures
import app.dadsaga.heroart.ChildGender
import app.dadsaga.heroart.ChildTrait
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.heroart.HeroItem
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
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

    @Test
    fun `given every hair, colour, beard and glasses, when drawn, then each is the feature it names`() {
        for (hair in DadAppearance.Hair.entries) {
            assertEquals(hair.name, DadAppearance(hair = hair).heroFeatures.hair.name)
        }
        for (color in DadAppearance.HairColor.entries) {
            assertEquals(color.name, DadAppearance(hairColor = color).heroFeatures.hairColor.name)
        }
        for (beard in DadAppearance.Beard.entries) {
            assertEquals(beard.name, DadAppearance(beard = beard).heroFeatures.beard.name)
        }
        // 1.0's two values draw what 1.0 drew: Cool Dad's shades over any pair, Smart Dad's own (ADR-0131 §1).
        assertEquals(
            listOf(
                HeroFeatures.Glasses.HEROS,
                HeroFeatures.Glasses.ROUND_UNDER_HEROS,
                HeroFeatures.Glasses.OFF,
                HeroFeatures.Glasses.ROUND,
                HeroFeatures.Glasses.SQUARE,
            ),
            listOf("none", "round", "off", "roundFrames", "square").map { stored ->
                val glasses = DadAppearance.Glasses.entries.single { it.rawValue == stored }
                DadAppearance(glasses = glasses).heroFeatures.glasses
            },
        )
        assertEquals(
            HeroFeatures(
                HeroFeatures.Hair.CURLY,
                HeroFeatures.HairColor.RED,
                HeroFeatures.Beard.SHORT,
                HeroFeatures.Glasses.ROUND_UNDER_HEROS,
            ),
            DadAppearance(
                DadAppearance.Hair.CURLY,
                DadAppearance.HairColor.RED,
                DadAppearance.Beard.SHORT,
                DadAppearance.Glasses.ROUND_UNDER_HEROS,
            ).heroFeatures,
        )
    }

    @Test
    fun `given every part of a child's look, when drawn, then each is the feature it names, and not chosen stays so`() {
        assertEquals(ChildFeatures.STANDARD, ChildLook().childFeatures)
        for (hair in ChildLook.Hair.entries) {
            assertEquals(hair.name, ChildLook(hair = hair).childFeatures.hair?.name)
        }
        for (color in ChildLook.HairColor.entries) {
            assertEquals(color.name, ChildLook(hairColor = color).childFeatures.hairColor?.name)
        }
        for (accessory in ChildLook.Accessory.entries) {
            assertEquals(accessory.name, ChildLook(accessory = accessory).childFeatures.accessory?.name)
        }
        for (glasses in ChildLook.Glasses.entries) {
            assertEquals(glasses.name, ChildLook(glasses = glasses).childFeatures.glasses?.name)
        }
        assertEquals(
            ChildFeatures(
                ChildFeatures.Hair.AFRO,
                ChildFeatures.HairColor.RED,
                ChildFeatures.Accessory.BOW,
                ChildFeatures.Glasses.SQUARE,
            ),
            ChildLook(
                ChildLook.Hair.AFRO,
                ChildLook.HairColor.RED,
                ChildLook.Accessory.BOW,
                ChildLook.Glasses.SQUARE,
            ).childFeatures,
        )
    }

    @Test
    fun `given every gear look and an unknown one, when drawn, then each its item, the unknown none`() {
        val looks = listOf("burpCloth", "burpClothGold", "mug", "thermos", "duck", "blocks", "diaperBag", "megaBag")

        assertEquals(HeroItem.entries.toList(), looks.map(::heroItem))
        assertNull(heroItem("unknownLook"))
    }

    @Test
    fun `given every first's trait, when drawn, then laugh smiles too, crawl and an unknown one draw nothing`() {
        assertEquals(
            listOf(
                ChildTrait.SMILE,
                ChildTrait.SMILE,
                ChildTrait.TOOTH,
                ChildTrait.WALKS,
                ChildTrait.PARTY_HAT,
                null,
                null,
            ),
            listOf("smile", "laugh", "tooth", "walk", "party-hat", "crawl", "juggle").map(::childTrait),
        )
    }
}
