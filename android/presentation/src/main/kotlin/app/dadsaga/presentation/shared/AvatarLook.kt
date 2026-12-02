package app.dadsaga.presentation.shared

import app.dadsaga.domain.Gender
import app.dadsaga.domain.SkinTone
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildGender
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

/** The content's own text, shown in the language the strings around it are in (ADR-0097 §6). */
fun ContentText.bilingual(): LocalizedText = LocalizedText.Bilingual(el = el, en = en)
