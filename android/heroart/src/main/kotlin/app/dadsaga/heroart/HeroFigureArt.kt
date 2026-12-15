package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtSize
import app.dadsaga.heroart.art.group
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.shape
import app.dadsaga.heroart.art.solid

/**
 * The dad as a description (ADR-0093), iOS's `HeroFigureArt`: pure builders, one per part, in the figure's design
 * canvas. Parts are placed from the canvas centre and listed back to front. The parts' builders are in the files named
 * as iOS's: `HeroBodyPartsArt.kt`, `HeroHairArt.kt`, `HeroBeardArt.kt`, `HeroOutfitsArt.kt`, `HeroGearArt.kt`,
 * `HeroItemsArt.kt` and `HeroItemArt.kt`.
 *
 * Each number is iOS's, and each sum keeps Swift's order and parentheses: `ContractHeroArtTests` compares the tree to
 * iOS's by bits.
 */
@Suppress("MagicNumber") // iOS's design units, verbatim; the golden checks each.
internal object HeroFigureArt {
    val CANVAS = ArtSize(110.0, 160.0)

    /** Between the bottom of the canvas and the ground the dad stands on. */
    const val GROUND_INSET = 11.0

    @Suppress("LongParameterList") // The figure's inputs, as the golden records them.
    fun figure(
        style: HeroStyle,
        skin: AvatarSkin,
        features: HeroFeatures,
        equipment: HeroEquipment,
        pose: HeroPose,
        isCheering: Boolean,
    ): ArtNode {
        // Super Dad hovers above the ground instead of standing on it.
        val hover = if (style == HeroStyle.HERO) pose.bob - 6 else 0.0
        val shadow =
            shape(
                "shadow",
                ArtShape.Ellipse,
                if (isCheering || style == HeroStyle.HERO) 42.0 else 58.0,
                10.0,
                solid(ink(HeroInk.INK, 0.15)),
                y = 69.0,
            )
        val body =
            group(
                "body",
                listOfNotNull(
                    backGear(style, pose.sway),
                    legs(style),
                    torso(style, pose.breath, skin),
                    equipment.item(HeroItem.Slot.HIP)?.let { hipItem(it, pose.glow) },
                    medals(equipment.medals),
                    arm(
                        style = style,
                        isRight = false,
                        angle = if (isCheering) 150.0 else 8 + pose.sway,
                        sway = pose.sway,
                        equipment = equipment,
                        skin = skin,
                    ),
                    arm(
                        style = style,
                        isRight = true,
                        angle = rightArmAngle(style, pose, isCheering),
                        sway = pose.sway,
                        equipment = equipment,
                        skin = skin,
                    ),
                    equipment.item(HeroItem.Slot.SHOULDER)?.let { shoulderItem(it, pose.glow) },
                ) + quiffEdge(style, pose, features) +
                    head(pose, isCheering, style.wornGlasses(features.glasses), features, skin, style.hatEdge) +
                    headgear(style, pose, features),
                y = 12 + pose.bob + hover + (if (isCheering) -18.0 else 0.0),
            )
        return group(
            "figure",
            listOfNotNull(shadow, equipment.item(HeroItem.Slot.GROUND)?.let { groundItem(it, pose.glow) }, body),
        )
    }

    private fun rightArmAngle(
        style: HeroStyle,
        pose: HeroPose,
        isCheering: Boolean,
    ): Double =
        when (style) {
            HeroStyle.HERO -> if (isCheering) -150.0 else -12.0
            HeroStyle.STRONG -> -12 - 45 * pose.pump
            else -> -12.0
        }
}
