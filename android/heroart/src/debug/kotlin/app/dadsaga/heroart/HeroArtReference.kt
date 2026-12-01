@file:Suppress("MagicNumber") // iOS's reference inputs, verbatim: medals counted as `ReferenceSet.swift` counts them.

package app.dadsaga.heroart

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import app.dadsaga.heroart.HeroFeatures.Beard
import app.dadsaga.heroart.HeroFeatures.Glasses
import app.dadsaga.heroart.HeroFeatures.Hair
import app.dadsaga.heroart.HeroFeatures.HairColor
import app.dadsaga.heroart.art.ArtCanvas
import java.util.Locale

/**
 * The reference set (ADR-0094 §5), in the debug build only: iOS's `Tools/LaunchLogo` `ReferenceSet`, the same 20
 * figures in the same order, each with the PNG iOS drew of it in `contract/hero-art/reference/`. The showcase draws
 * each one beside its PNG, still and cheering as recorded, to be compared by eye.
 */
object HeroArtReference {
    /** One figure: its PNG's name, whether it is drawn dark, and the figure itself at a height. */
    class Figure internal constructor(
        val file: String,
        val isDark: Boolean,
        /** The design canvas's width against its height. */
        val aspectRatio: Double,
        val draw: @Composable (height: Dp) -> Unit,
    )

    val figures: List<Figure> by lazy { dads() + children() }

    private class Dad(
        val style: HeroStyle,
        val features: HeroFeatures,
        val skin: AvatarSkin,
        val items: List<HeroItem>,
        val medals: Int,
        val cheers: Boolean,
        val isDark: Boolean,
    )

    @Suppress("LongParameterList") // iOS's `dad(…)`, argument for argument.
    private fun dad(
        style: HeroStyle,
        hair: Hair,
        color: HairColor,
        beard: Beard,
        glasses: Glasses,
        skin: AvatarSkin,
        items: List<HeroItem>,
        medals: Int,
        cheers: Boolean,
        isDark: Boolean,
    ) = Dad(style, HeroFeatures(hair, color, beard, glasses), skin, items, medals, cheers, isDark)

    private const val LIGHT = false
    private const val DARK = true

    @Suppress("LongMethod") // iOS's table, entry for entry.
    private fun dads(): List<Figure> =
        listOf(
            dad(
                HeroStyle.HERO,
                Hair.SHORT,
                HairColor.BROWN,
                Beard.FULL,
                Glasses.NONE,
                AvatarSkin.MEDIUM_LIGHT,
                listOf(),
                0,
                false,
                LIGHT,
            ),
            dad(
                HeroStyle.HERO,
                Hair.SHAVED,
                HairColor.GREY,
                Beard.SHORT,
                Glasses.ROUND,
                AvatarSkin.MEDIUM,
                listOf(HeroItem.THERMOS),
                0,
                true,
                DARK,
            ),
            dad(
                HeroStyle.COOL,
                Hair.CURLY,
                HairColor.BLACK,
                Beard.SHORT,
                Glasses.ROUND,
                AvatarSkin.DARK,
                listOf(HeroItem.BURP_CLOTH),
                1,
                false,
                DARK,
            ),
            dad(
                HeroStyle.COOL,
                Hair.LONG,
                HairColor.RED,
                Beard.FULL,
                Glasses.NONE,
                AvatarSkin.LIGHT,
                listOf(HeroItem.BLOCKS),
                2,
                true,
                LIGHT,
            ),
            dad(
                HeroStyle.STRONG,
                Hair.LONG,
                HairColor.BLOND,
                Beard.NONE,
                Glasses.NONE,
                AvatarSkin.LIGHT,
                listOf(HeroItem.MUG),
                2,
                false,
                LIGHT,
            ),
            dad(
                HeroStyle.STRONG,
                Hair.SHORT,
                HairColor.BLACK,
                Beard.SHORT,
                Glasses.ROUND,
                AvatarSkin.DARK,
                listOf(HeroItem.BURP_CLOTH, HeroItem.MUG, HeroItem.DUCK, HeroItem.DIAPER_BAG),
                3,
                true,
                DARK,
            ),
            dad(
                HeroStyle.SMART,
                Hair.SHAVED,
                HairColor.GREY,
                Beard.FULL,
                Glasses.NONE,
                AvatarSkin.MEDIUM,
                listOf(HeroItem.DUCK),
                3,
                false,
                DARK,
            ),
            dad(
                HeroStyle.SMART,
                Hair.CURLY,
                HairColor.BLOND,
                Beard.NONE,
                Glasses.NONE,
                AvatarSkin.MEDIUM_DARK,
                listOf(HeroItem.BURP_CLOTH_GOLD, HeroItem.MEGA_BAG),
                1,
                true,
                LIGHT,
            ),
            dad(
                HeroStyle.CHEF,
                Hair.SHORT,
                HairColor.RED,
                Beard.NONE,
                Glasses.ROUND,
                AvatarSkin.MEDIUM_DARK,
                listOf(HeroItem.DIAPER_BAG),
                4,
                false,
                LIGHT,
            ),
            dad(
                HeroStyle.CHEF,
                Hair.LONG,
                HairColor.BROWN,
                Beard.SHORT,
                Glasses.NONE,
                AvatarSkin.MEDIUM,
                listOf(HeroItem.MUG),
                0,
                true,
                DARK,
            ),
            dad(
                HeroStyle.FIXER,
                Hair.CURLY,
                HairColor.BROWN,
                Beard.SHORT,
                Glasses.ROUND,
                AvatarSkin.MEDIUM_LIGHT,
                listOf(HeroItem.BURP_CLOTH_GOLD, HeroItem.THERMOS, HeroItem.BLOCKS, HeroItem.MEGA_BAG),
                6,
                false,
                DARK,
            ),
            dad(
                HeroStyle.FIXER,
                Hair.SHAVED,
                HairColor.BLACK,
                Beard.NONE,
                Glasses.ROUND,
                AvatarSkin.LIGHT,
                listOf(HeroItem.DUCK, HeroItem.DIAPER_BAG),
                5,
                true,
                LIGHT,
            ),
        ).mapIndexed { index, dad ->
            Figure(
                file =
                    String.format(
                        Locale.ROOT,
                        "dad-%02d-%s-%s-%s.png",
                        index + 1,
                        name(dad.style),
                        pose(dad.cheers),
                        scheme(dad.isDark),
                    ),
                isDark = dad.isDark,
                aspectRatio = HeroAvatarDefaults.ASPECT_RATIO,
            ) { height ->
                HeroFigure(
                    style = dad.style,
                    skin = dad.skin,
                    features = dad.features,
                    equipment = HeroEquipment(dad.items, dad.medals),
                    pose = HeroPose.REST,
                    isCheering = dad.cheers,
                    modifier = Modifier.size(height * HeroAvatarDefaults.ASPECT_RATIO.toFloat(), height),
                )
            }
        }

    private class Child(
        val stage: ChildStage,
        val gender: ChildGender,
        val traits: Set<ChildTrait>,
        val skin: AvatarSkin,
        val cheers: Boolean,
        val isDark: Boolean,
    )

    private fun children(): List<Figure> =
        listOf(
            Child(ChildStage.BABY, ChildGender.BOY, setOf(), AvatarSkin.MEDIUM_LIGHT, false, LIGHT),
            Child(
                ChildStage.BABY,
                ChildGender.GIRL,
                setOf(ChildTrait.TOOTH, ChildTrait.PARTY_HAT),
                AvatarSkin.DARK,
                true,
                DARK,
            ),
            Child(ChildStage.TODDLER, ChildGender.BOY, setOf(ChildTrait.PARTY_HAT), AvatarSkin.MEDIUM, false, DARK),
            Child(ChildStage.TODDLER, ChildGender.GIRL, setOf(), AvatarSkin.LIGHT, true, LIGHT),
            Child(ChildStage.PRESCHOOLER, ChildGender.BOY, setOf(), AvatarSkin.MEDIUM_DARK, true, DARK),
            Child(
                ChildStage.PRESCHOOLER,
                ChildGender.GIRL,
                setOf(ChildTrait.PARTY_HAT),
                AvatarSkin.MEDIUM_LIGHT,
                false,
                LIGHT,
            ),
            Child(ChildStage.KID, ChildGender.BOY, setOf(), AvatarSkin.DARK, false, LIGHT),
            Child(ChildStage.KID, ChildGender.GIRL, setOf(ChildTrait.TOOTH), AvatarSkin.MEDIUM, true, DARK),
        ).mapIndexed { index, child ->
            Figure(
                file =
                    String.format(
                        Locale.ROOT,
                        "child-%02d-%s-%s-%s-%s.png",
                        DAD_COUNT + index + 1,
                        name(child.stage),
                        name(child.gender),
                        pose(child.cheers),
                        scheme(child.isDark),
                    ),
                isDark = child.isDark,
                aspectRatio = ChildAvatarDefaults.ASPECT_RATIO,
            ) { height ->
                val node =
                    remember(child) {
                        ChildFigureArt.figure(
                            child.stage,
                            child.gender,
                            child.skin,
                            child.traits,
                            HeroPose.REST,
                            child.cheers,
                        )
                    }
                ArtCanvas(
                    node,
                    ChildFigureArt.CANVAS,
                    Modifier.size(height * ChildAvatarDefaults.ASPECT_RATIO.toFloat(), height),
                )
            }
        }

    private const val DAD_COUNT = 12

    private fun pose(cheers: Boolean) = if (cheers) "cheer" else "rest"

    private fun scheme(isDark: Boolean) = if (isDark) "dark" else "light"

    /** Swift's case name: `PRESCHOOLER` is `preschooler`; none of these has two words. */
    private fun name(entry: Enum<*>) = entry.name.lowercase()
}
