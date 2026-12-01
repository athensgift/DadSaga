package app.dadsaga.heroart.art

import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildStage
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.heroart.HeroInk

/** A colour of the drawing, by reference: the renderer resolves it in the current appearance (ADR-0093 §3). */
internal data class ArtColor(
    val ref: Ref,
    val opacity: Double = 1.0,
) {
    sealed interface Ref {
        data class Ink(
            val ink: HeroInk,
        ) : Ref

        data class Skin(
            val skin: AvatarSkin,
            val part: AvatarSkin.Part,
        ) : Ref

        data class Hair(
            val color: HeroFeatures.HairColor,
        ) : Ref

        /** A child's garment, by age stage (ADR-0094 §2). */
        data class Clothes(
            val stage: ChildStage,
            val part: ChildStage.Clothes,
        ) : Ref

        /** The steam over a hot drink. */
        data object TextSecondary : Ref
    }
}

internal fun ink(
    ink: HeroInk,
    opacity: Double = 1.0,
): ArtColor = ArtColor(ArtColor.Ref.Ink(ink), opacity)

internal fun skin(
    skin: AvatarSkin,
    part: AvatarSkin.Part,
): ArtColor = ArtColor(ArtColor.Ref.Skin(skin, part))

internal fun hair(
    color: HeroFeatures.HairColor,
    opacity: Double = 1.0,
): ArtColor = ArtColor(ArtColor.Ref.Hair(color), opacity)

internal fun clothes(
    stage: ChildStage,
    part: ChildStage.Clothes,
): ArtColor = ArtColor(ArtColor.Ref.Clothes(stage, part))

internal fun textSecondary(opacity: Double): ArtColor = ArtColor(ArtColor.Ref.TextSecondary, opacity)
