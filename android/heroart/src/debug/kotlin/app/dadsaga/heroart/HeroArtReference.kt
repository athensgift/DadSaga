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
 * The reference set (ADR-0094 §5), in the debug build only: iOS's `Tools/LaunchLogo` `ReferenceSet`, the same 34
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

    val figures: List<Figure> by lazy {
        // Numbered in one row, the looks of ADR-0131 after 1.0's, as iOS numbers them.
        dads(dads, first = 1) +
            children(children, first = 13) +
            dads(dadLooks, first = 21) +
            children(childLooks, first = 29)
    }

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

    private val dads =
        listOf(
            dad(
                HeroStyle.HERO,
                Hair.SHORT,
                HairColor.BROWN,
                Beard.FULL,
                Glasses.HEROS,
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
                Glasses.ROUND_UNDER_HEROS,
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
                Glasses.ROUND_UNDER_HEROS,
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
                Glasses.HEROS,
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
                Glasses.HEROS,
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
                Glasses.ROUND_UNDER_HEROS,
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
                Glasses.HEROS,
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
                Glasses.HEROS,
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
                Glasses.ROUND_UNDER_HEROS,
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
                Glasses.HEROS,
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
                Glasses.ROUND_UNDER_HEROS,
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
                Glasses.ROUND_UNDER_HEROS,
                AvatarSkin.LIGHT,
                listOf(HeroItem.DUCK, HeroItem.DIAPER_BAG),
                5,
                true,
                LIGHT,
            ),
        )

    /**
     * Each new hair, beard, colour and pair of glasses at least once, some hair free and some under a hat or a band
     * (ADR-0131 §7); `dad.json` holds the combinations.
     */
    private val dadLooks =
        listOf(
            dad(
                HeroStyle.HERO,
                Hair.SHORT,
                HairColor.WHITE,
                Beard.LONG,
                Glasses.OFF,
                AvatarSkin.MEDIUM_LIGHT,
                emptyList(),
                0,
                false,
                LIGHT,
            ),
            dad(
                HeroStyle.COOL,
                Hair.AFRO,
                HairColor.BLACK,
                Beard.GOATEE,
                Glasses.HEROS,
                AvatarSkin.DARK,
                listOf(HeroItem.MUG),
                1,
                true,
                DARK,
            ),
            dad(
                HeroStyle.STRONG,
                Hair.BRAIDS,
                HairColor.SALT_AND_PEPPER,
                Beard.MOUSTACHE,
                Glasses.SQUARE,
                AvatarSkin.MEDIUM_DARK,
                emptyList(),
                0,
                false,
                LIGHT,
            ),
            dad(
                HeroStyle.SMART,
                Hair.TURBAN,
                HairColor.DARK_BLOND,
                Beard.STUBBLE,
                Glasses.ROUND,
                AvatarSkin.MEDIUM,
                emptyList(),
                2,
                false,
                DARK,
            ),
            dad(
                HeroStyle.CHEF,
                Hair.PONYTAIL,
                HairColor.BROWN,
                Beard.STUBBLE,
                Glasses.OFF,
                AvatarSkin.LIGHT,
                emptyList(),
                0,
                false,
                DARK,
            ),
            dad(
                HeroStyle.FIXER,
                Hair.THINNING,
                HairColor.SALT_AND_PEPPER,
                Beard.LONG,
                Glasses.SQUARE,
                AvatarSkin.MEDIUM_LIGHT,
                listOf(HeroItem.DUCK),
                0,
                true,
                LIGHT,
            ),
            dad(
                HeroStyle.STRONG,
                Hair.BUN,
                HairColor.WHITE,
                Beard.FULL,
                Glasses.ROUND,
                AvatarSkin.MEDIUM,
                emptyList(),
                0,
                false,
                DARK,
            ),
            dad(
                HeroStyle.HERO,
                Hair.SIDE_PART,
                HairColor.DARK_BLOND,
                Beard.MOUSTACHE,
                Glasses.SQUARE,
                AvatarSkin.LIGHT,
                emptyList(),
                0,
                false,
                LIGHT,
            ),
        )

    private fun dads(
        dads: List<Dad>,
        first: Int,
    ): List<Figure> =
        dads.mapIndexed { index, dad ->
            Figure(
                file =
                    String.format(
                        Locale.ROOT,
                        "dad-%02d-%s-%s-%s.png",
                        first + index,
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
        val features: ChildFeatures = ChildFeatures.STANDARD,
    )

    private val children =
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
        )

    private val childLooks =
        listOf(
            Child(
                ChildStage.BABY,
                ChildGender.BOY,
                setOf(ChildTrait.SMILE),
                AvatarSkin.LIGHT,
                false,
                LIGHT,
                ChildFeatures(
                    ChildFeatures.Hair.CURLY,
                    ChildFeatures.HairColor.RED,
                    accessory = ChildFeatures.Accessory.BOW,
                    glasses = ChildFeatures.Glasses.ROUND,
                ),
            ),
            Child(
                ChildStage.TODDLER,
                ChildGender.GIRL,
                setOf(),
                AvatarSkin.DARK,
                true,
                DARK,
                ChildFeatures(
                    ChildFeatures.Hair.AFRO,
                    ChildFeatures.HairColor.BLACK,
                    accessory = ChildFeatures.Accessory.HEADBAND,
                ),
            ),
            Child(
                ChildStage.PRESCHOOLER,
                ChildGender.BOY,
                setOf(),
                AvatarSkin.MEDIUM,
                false,
                LIGHT,
                ChildFeatures(
                    ChildFeatures.Hair.LONG,
                    ChildFeatures.HairColor.BLOND,
                    accessory = ChildFeatures.Accessory.CLIP,
                    glasses = ChildFeatures.Glasses.SQUARE,
                ),
            ),
            Child(
                ChildStage.PRESCHOOLER,
                ChildGender.GIRL,
                setOf(),
                AvatarSkin.MEDIUM_LIGHT,
                false,
                DARK,
                ChildFeatures(
                    ChildFeatures.Hair.BRAIDS,
                    ChildFeatures.HairColor.DARK_BLOND,
                ),
            ),
            Child(
                ChildStage.KID,
                ChildGender.BOY,
                setOf(ChildTrait.PARTY_HAT),
                AvatarSkin.MEDIUM_DARK,
                false,
                LIGHT,
                ChildFeatures(
                    ChildFeatures.Hair.PONYTAIL,
                    accessory = ChildFeatures.Accessory.HEADBAND,
                    glasses = ChildFeatures.Glasses.ROUND,
                ),
            ),
            Child(
                ChildStage.KID,
                ChildGender.GIRL,
                setOf(),
                AvatarSkin.LIGHT,
                true,
                DARK,
                ChildFeatures(
                    ChildFeatures.Hair.PIGTAILS,
                    ChildFeatures.HairColor.RED,
                    accessory = ChildFeatures.Accessory.OFF,
                    glasses = ChildFeatures.Glasses.SQUARE,
                ),
            ),
        )

    private fun children(
        children: List<Child>,
        first: Int,
    ): List<Figure> =
        children.mapIndexed { index, child ->
            Figure(
                file =
                    String.format(
                        Locale.ROOT,
                        "child-%02d-%s-%s-%s-%s.png",
                        first + index,
                        name(child.stage),
                        name(child.gender),
                        pose(child.cheers),
                        scheme(child.isDark),
                    ),
                isDark = child.isDark,
                aspectRatio = ChildAvatarDefaults.ASPECT_RATIO,
            ) { height ->
                ChildFigure(
                    stage = child.stage,
                    gender = child.gender,
                    skin = child.skin,
                    traits = child.traits,
                    pose = HeroPose.REST,
                    isCheering = child.cheers,
                    features = child.features,
                    modifier = Modifier.size(height * ChildAvatarDefaults.ASPECT_RATIO.toFloat(), height),
                )
            }
        }

    private fun pose(cheers: Boolean) = if (cheers) "cheer" else "rest"

    private fun scheme(isDark: Boolean) = if (isDark) "dark" else "light"

    /** Swift's case name: `PRESCHOOLER` is `preschooler`; none of these has two words. */
    private fun name(entry: Enum<*>) = entry.name.lowercase()
}
