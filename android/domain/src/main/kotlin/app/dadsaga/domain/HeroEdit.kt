package app.dadsaga.domain

/**
 * The hero fields an edit on "Your hero" sets; `null` leaves the stored value, even one this version can't name
 * (ADR-0065 §1). Never the children, the kept title or the id. [DadAppearance.Beard.NONE] and
 * [DadAppearance.Glasses.NONE] are parts set, unlike `null`.
 */
data class HeroEdit(
    val heroClassID: String? = null,
    val dadSkinTone: SkinTone? = null,
    val hair: DadAppearance.Hair? = null,
    val hairColor: DadAppearance.HairColor? = null,
    val beard: DadAppearance.Beard? = null,
    val glasses: DadAppearance.Glasses? = null,
) {
    val isEmpty: Boolean
        get() =
            heroClassID == null && dadSkinTone == null && hair == null && hairColor == null && beard == null &&
                glasses == null

    /** [profile] with this edit's fields set on it. */
    fun appliedTo(profile: PlayerProfile): PlayerProfile =
        profile.copy(
            heroClassID = heroClassID ?: profile.heroClassID,
            dadSkinTone = dadSkinTone ?: profile.dadSkinTone,
            dadAppearance =
                profile.dadAppearance.copy(
                    hair = hair ?: profile.dadAppearance.hair,
                    hairColor = hairColor ?: profile.dadAppearance.hairColor,
                    beard = beard ?: profile.dadAppearance.beard,
                    glasses = glasses ?: profile.dadAppearance.glasses,
                ),
        )
}
