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
import app.dadsaga.domain.LocalizedText as ContentText

/*
 * The Domain's values as `:heroart` draws them and the view states carry them (ADR-0097 §3): iOS's `SkinToneChoice`,
 * `GenderChoice` and `HeroLook`, which `:heroart`'s enums already are.
 */

val SkinTone.avatarSkin: AvatarSkin
    get() =
        when (this) {
            SkinTone.LIGHT -> AvatarSkin.LIGHT
            SkinTone.MEDIUM_LIGHT -> AvatarSkin.MEDIUM_LIGHT
            SkinTone.MEDIUM -> AvatarSkin.MEDIUM
            SkinTone.MEDIUM_DARK -> AvatarSkin.MEDIUM_DARK
            SkinTone.DARK -> AvatarSkin.DARK
        }

val AvatarSkin.skinTone: SkinTone
    get() =
        when (this) {
            AvatarSkin.LIGHT -> SkinTone.LIGHT
            AvatarSkin.MEDIUM_LIGHT -> SkinTone.MEDIUM_LIGHT
            AvatarSkin.MEDIUM -> SkinTone.MEDIUM
            AvatarSkin.MEDIUM_DARK -> SkinTone.MEDIUM_DARK
            AvatarSkin.DARK -> SkinTone.DARK
        }

val Gender.childGender: ChildGender
    get() =
        when (this) {
            Gender.BOY -> ChildGender.BOY
            Gender.GIRL -> ChildGender.GIRL
        }

val ChildGender.gender: Gender
    get() =
        when (this) {
            ChildGender.BOY -> Gender.BOY
            ChildGender.GIRL -> Gender.GIRL
        }

/**
 * The drawing a hero class is drawn with, from the content's `look`. An unknown look (a hero class removed from the
 * content, say) is Super Dad's, so the screen never breaks.
 */
fun heroStyle(look: String?): HeroStyle =
    when (look) {
        "cool" -> HeroStyle.COOL
        "strong" -> HeroStyle.STRONG
        "smart" -> HeroStyle.SMART
        "chef" -> HeroStyle.CHEF
        "fixer" -> HeroStyle.FIXER
        else -> HeroStyle.HERO
    }

/** The dad's own look as the hero is drawn with it (ADR-0044, ADR-0098 §5), iOS's `DadAppearanceChoice`. */
val DadAppearance.heroFeatures: HeroFeatures
    get() =
        HeroFeatures(
            hair =
                when (hair) {
                    DadAppearance.Hair.SHORT -> HeroFeatures.Hair.SHORT
                    DadAppearance.Hair.CURLY -> HeroFeatures.Hair.CURLY
                    DadAppearance.Hair.LONG -> HeroFeatures.Hair.LONG
                    DadAppearance.Hair.SHAVED -> HeroFeatures.Hair.SHAVED
                    DadAppearance.Hair.THINNING -> HeroFeatures.Hair.THINNING
                    DadAppearance.Hair.AFRO -> HeroFeatures.Hair.AFRO
                    DadAppearance.Hair.BRAIDS -> HeroFeatures.Hair.BRAIDS
                    DadAppearance.Hair.BUN -> HeroFeatures.Hair.BUN
                    DadAppearance.Hair.PONYTAIL -> HeroFeatures.Hair.PONYTAIL
                    DadAppearance.Hair.SIDE_PART -> HeroFeatures.Hair.SIDE_PART
                    DadAppearance.Hair.TURBAN -> HeroFeatures.Hair.TURBAN
                },
            hairColor =
                when (hairColor) {
                    DadAppearance.HairColor.BLACK -> HeroFeatures.HairColor.BLACK
                    DadAppearance.HairColor.BROWN -> HeroFeatures.HairColor.BROWN
                    DadAppearance.HairColor.DARK_BLOND -> HeroFeatures.HairColor.DARK_BLOND
                    DadAppearance.HairColor.BLOND -> HeroFeatures.HairColor.BLOND
                    DadAppearance.HairColor.RED -> HeroFeatures.HairColor.RED
                    DadAppearance.HairColor.GREY -> HeroFeatures.HairColor.GREY
                    DadAppearance.HairColor.SALT_AND_PEPPER -> HeroFeatures.HairColor.SALT_AND_PEPPER
                    DadAppearance.HairColor.WHITE -> HeroFeatures.HairColor.WHITE
                },
            beard =
                when (beard) {
                    DadAppearance.Beard.NONE -> HeroFeatures.Beard.NONE
                    DadAppearance.Beard.SHORT -> HeroFeatures.Beard.SHORT
                    DadAppearance.Beard.FULL -> HeroFeatures.Beard.FULL
                    DadAppearance.Beard.MOUSTACHE -> HeroFeatures.Beard.MOUSTACHE
                    DadAppearance.Beard.GOATEE -> HeroFeatures.Beard.GOATEE
                    DadAppearance.Beard.STUBBLE -> HeroFeatures.Beard.STUBBLE
                    DadAppearance.Beard.LONG -> HeroFeatures.Beard.LONG
                },
            glasses =
                when (glasses) {
                    DadAppearance.Glasses.HEROS -> HeroFeatures.Glasses.HEROS
                    DadAppearance.Glasses.ROUND_UNDER_HEROS -> HeroFeatures.Glasses.ROUND_UNDER_HEROS
                    DadAppearance.Glasses.OFF -> HeroFeatures.Glasses.OFF
                    DadAppearance.Glasses.ROUND -> HeroFeatures.Glasses.ROUND
                    DadAppearance.Glasses.SQUARE -> HeroFeatures.Glasses.SQUARE
                },
        )

/** A child's own look as it is drawn, a part not chosen staying so (ADR-0131 §2), iOS's `ChildLookChoice`. */
val ChildLook.childFeatures: ChildFeatures
    get() =
        ChildFeatures(
            hair =
                when (hair) {
                    null -> null
                    ChildLook.Hair.LITTLE -> ChildFeatures.Hair.LITTLE
                    ChildLook.Hair.SHORT -> ChildFeatures.Hair.SHORT
                    ChildLook.Hair.CURLY -> ChildFeatures.Hair.CURLY
                    ChildLook.Hair.AFRO -> ChildFeatures.Hair.AFRO
                    ChildLook.Hair.LONG -> ChildFeatures.Hair.LONG
                    ChildLook.Hair.PONYTAIL -> ChildFeatures.Hair.PONYTAIL
                    ChildLook.Hair.PIGTAILS -> ChildFeatures.Hair.PIGTAILS
                    ChildLook.Hair.BRAIDS -> ChildFeatures.Hair.BRAIDS
                },
            hairColor =
                when (hairColor) {
                    null -> null
                    ChildLook.HairColor.BLACK -> ChildFeatures.HairColor.BLACK
                    ChildLook.HairColor.BROWN -> ChildFeatures.HairColor.BROWN
                    ChildLook.HairColor.DARK_BLOND -> ChildFeatures.HairColor.DARK_BLOND
                    ChildLook.HairColor.BLOND -> ChildFeatures.HairColor.BLOND
                    ChildLook.HairColor.RED -> ChildFeatures.HairColor.RED
                },
            accessory =
                when (accessory) {
                    null -> null
                    ChildLook.Accessory.OFF -> ChildFeatures.Accessory.OFF
                    ChildLook.Accessory.BOW -> ChildFeatures.Accessory.BOW
                    ChildLook.Accessory.CLIP -> ChildFeatures.Accessory.CLIP
                    ChildLook.Accessory.HEADBAND -> ChildFeatures.Accessory.HEADBAND
                },
            glasses =
                when (glasses) {
                    null -> null
                    ChildLook.Glasses.ROUND -> ChildFeatures.Glasses.ROUND
                    ChildLook.Glasses.SQUARE -> ChildFeatures.Glasses.SQUARE
                },
        )

/** A piece of earned gear as drawn on the hero, from the content's `look`; an unknown look isn't drawn (iOS's). */
fun heroItem(look: String): HeroItem? =
    when (look) {
        "burpCloth" -> HeroItem.BURP_CLOTH
        "burpClothGold" -> HeroItem.BURP_CLOTH_GOLD
        "mug" -> HeroItem.MUG
        "thermos" -> HeroItem.THERMOS
        "duck" -> HeroItem.DUCK
        "blocks" -> HeroItem.BLOCKS
        "diaperBag" -> HeroItem.DIAPER_BAG
        "megaBag" -> HeroItem.MEGA_BAG
        else -> null
    }

/** A child's visible change from a captured first's `companionTrait`; one with no drawing ("crawl") is `null`. */
fun childTrait(content: String): ChildTrait? =
    when (content) {
        "smile", "laugh" -> ChildTrait.SMILE
        "tooth" -> ChildTrait.TOOTH
        "walk" -> ChildTrait.WALKS
        "party-hat" -> ChildTrait.PARTY_HAT
        else -> null
    }

/** The content's own text, shown in the language the strings around it are in (ADR-0097 §6). */
fun ContentText.bilingual(): LocalizedText = LocalizedText.Bilingual(el = el, en = en)
