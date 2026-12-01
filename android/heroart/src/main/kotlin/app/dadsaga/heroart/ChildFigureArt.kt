@file:Suppress("MagicNumber") // iOS's design units, verbatim; the golden checks each.

package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtClip
import app.dadsaga.heroart.art.ArtColor
import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPaint
import app.dadsaga.heroart.art.ArtScale
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtSize
import app.dadsaga.heroart.art.ArtStroke
import app.dadsaga.heroart.art.clothes
import app.dadsaga.heroart.art.degrees
import app.dadsaga.heroart.art.gradient
import app.dadsaga.heroart.art.group
import app.dadsaga.heroart.art.hair
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.shape
import app.dadsaga.heroart.art.skin
import app.dadsaga.heroart.art.solid

/**
 * A child as a description (ADR-0094), iOS's `ChildFigureArt`, as [HeroFigureArt] is the dad: pure builders in the
 * child's design canvas, parts placed from the canvas centre and listed back to front. Every stage stands on the same
 * ground line, so children of different ages side by side keep their real height difference.
 *
 * Each number is iOS's, and each sum keeps Swift's order: `ContractHeroArtTests` compares the tree to iOS's by bits.
 */
internal object ChildFigureArt {
    val CANVAS = ArtSize(80.0, 120.0)

    /** Between the bottom of the canvas and the ground the child stands on. */
    const val GROUND_INSET = 6.0

    /** The ground line, below the canvas centre. */
    private const val GROUND = 54.0

    @Suppress("LongParameterList") // The figure's inputs, as the golden records them.
    fun figure(
        stage: ChildStage,
        gender: ChildGender,
        skin: AvatarSkin,
        traits: Set<ChildTrait>,
        pose: HeroPose,
        isCheering: Boolean,
    ): ArtNode {
        // A baby who has taken first steps stands like a toddler.
        val standing = if (stage == ChildStage.BABY && ChildTrait.WALKS in traits) ChildStage.TODDLER else stage
        val body = ChildBody(standing, gender, skin, traits, pose, isCheering)
        val shadow =
            shape(
                "shadow",
                ArtShape.Ellipse,
                if (isCheering) 26.0 else 40.0,
                7.0,
                solid(ink(HeroInk.INK, 0.13)),
                y = GROUND,
            )
        // Scaled about the ground point, so the feet stay on the ground.
        val scale = Proportions.of(standing).scale
        val child =
            group(
                "child",
                body.parts,
                y =
                    GROUND + (if (standing == ChildStage.BABY) 0.0 else pose.bob * 0.6) +
                        (if (isCheering) -12.0 else 0.0),
                scale = ArtScale(scale, scale),
            )
        return group("figure", listOf(shadow, child))
    }

    /** Body proportions per stage, in the stage's own units (before [scale]). Younger: bigger head, shorter legs. */
    data class Proportions(
        val scale: Double,
        val headRadius: Double,
        val torso: ArtSize,
        val legHeight: Double,
    ) {
        companion object {
            fun of(stage: ChildStage): Proportions =
                when (stage) {
                    ChildStage.BABY -> Proportions(0.6, 22.0, ArtSize(32.0, 26.0), 0.0)
                    ChildStage.TODDLER -> Proportions(0.7, 21.0, ArtSize(30.0, 25.0), 15.0)
                    ChildStage.PRESCHOOLER -> Proportions(0.84, 20.0, ArtSize(30.0, 28.0), 21.0)
                    ChildStage.KID -> Proportions(0.97, 19.0, ArtSize(31.0, 32.0), 27.0)
                }
        }
    }
}

private val SIDES = listOf("left" to -1.0, "right" to 1.0)

/** iOS's `Body`: the child's parts, back to front. */
@Suppress("TooManyFunctions") // One builder per part, as iOS's.
private class ChildBody(
    private val stage: ChildStage,
    private val gender: ChildGender,
    private val skin: AvatarSkin,
    private val traits: Set<ChildTrait>,
    private val pose: HeroPose,
    private val isCheering: Boolean,
) {
    private val proportions = ChildFigureArt.Proportions.of(stage)
    private val radius = proportions.headRadius
    private val torso = proportions.torso
    private val torsoBottom = if (stage == ChildStage.BABY) -8.0 else -proportions.legHeight
    private val torsoCentre = torsoBottom - torso.height / 2
    private val headCentre = torsoBottom - torso.height - radius + 5
    private val hair: ArtColor = hair(skin.naturalHair)
    private val clothes: ArtPaint =
        gradient(clothes(stage, ChildStage.Clothes.BASE), clothes(stage, ChildStage.Clothes.SHADE))

    /** Back to front, as the ground line's group draws them. */
    val parts: List<ArtNode>
        get() =
            listOfNotNull(
                if (stage == ChildStage.KID) backpack() else null,
                hairBehind(),
                legs(),
                torso(),
                arm(SIDES[0]),
                arm(SIDES[1]),
                head(),
                hairOnTop(),
                face(),
                if (ChildTrait.PARTY_HAT in traits) partyHat() else null,
                if (stage == ChildStage.TODDLER) teddy() else null,
            )

    private fun backpack(): ArtNode =
        shape(
            "backpack",
            ArtShape.RoundedRectangle(7.0),
            torso.width + 8,
            torso.height - 2,
            gradient(ink(HeroInk.BLUE), ink(HeroInk.NAVY_SHADE)),
            y = torsoCentre - 2,
        )

    private fun legs(): ArtNode =
        group(
            "legs",
            SIDES.flatMap { (name, side) ->
                if (stage == ChildStage.BABY) {
                    // Sitting: short legs pointing forward and out.
                    listOf(
                        shape(
                            "leg.$name",
                            ArtShape.Capsule,
                            22.0,
                            12.0,
                            clothes,
                            x = side * 12,
                            y = -5.0,
                            rotation = degrees(side * 18),
                        ),
                        shape(
                            "foot.$name",
                            ArtShape.Circle,
                            10.0,
                            10.0,
                            solid(skin(skin, AvatarSkin.Part.BASE)),
                            x = side * 23,
                            y = -2.0,
                        ),
                    )
                } else {
                    standingLeg(name, side)
                }
            },
        )

    private fun standingLeg(
        name: String,
        side: Double,
    ): List<ArtNode> {
        val legHeight = proportions.legHeight
        val leg = if (stage == ChildStage.TODDLER) skin(skin, AvatarSkin.Part.BASE) else ink(HeroInk.CLOTH)
        val shoe = ink(if (stage == ChildStage.KID) HeroInk.HIGHLIGHT else HeroInk.LEATHER)
        return listOf(
            shape(
                "leg.$name",
                ArtShape.RoundedRectangle(4.0),
                10.0,
                legHeight + 2,
                solid(leg),
                x = side * 7,
                y = -legHeight / 2,
            ),
            shape("shoe.$name", ArtShape.Capsule, 14.0, 7.0, solid(shoe), x = side * 8.5, y = -2.0),
            shape(
                "shoeEdge.$name",
                ArtShape.Capsule,
                14.0,
                7.0,
                ArtPaint.StrokeBorder(ink(HeroInk.INK, 0.25), ArtStroke(1.0)),
                x = side * 8.5,
                y = -2.0,
            ),
        )
    }

    private fun torso(): ArtNode {
        val body =
            shape(
                "body",
                ArtShape.RoundedRectangle(if (stage == ChildStage.BABY) 14.0 else 11.0),
                torso.width,
                torso.height,
                clothes,
            )
        val details =
            when (stage) {
                ChildStage.BABY -> {
                    listOf(ArtNode("star", ArtContent.Symbol("star.fill", 9.0, ink(HeroInk.HIGHLIGHT, 0.85))))
                }

                // Dungarees bib and straps' buttons.
                ChildStage.TODDLER -> {
                    listOf(
                        shape(
                            "bib",
                            ArtShape.RoundedRectangle(3.0),
                            16.0,
                            12.0,
                            solid(clothes(stage, ChildStage.Clothes.SHADE)),
                            y = 5.0,
                        ),
                    ) +
                        SIDES.map { (name, side) ->
                            shape("button.$name", ArtShape.Circle, 3.0, 3.0, solid(ink(HeroInk.GOLD)), x = side * 6)
                        }
                }

                // The highlight was the badge's overlay: centred on it.
                ChildStage.PRESCHOOLER -> {
                    listOf(
                        shape("badge", ArtShape.Circle, 9.0, 9.0, solid(ink(HeroInk.GOLD)), y = 1.0),
                        shape("badgeCentre", ArtShape.Circle, 3.0, 3.0, solid(ink(HeroInk.HIGHLIGHT)), y = 1.0),
                    )
                }

                ChildStage.KID -> {
                    SIDES.map { (name, side) ->
                        shape(
                            "strap.$name",
                            ArtShape.Capsule,
                            4.0,
                            torso.height - 4,
                            solid(ink(HeroInk.NAVY_SHADE)),
                            x = side * 9,
                        )
                    }
                }
            }
        return group("torso", listOf(body) + details, y = torsoCentre)
    }

    /** The sleeve and the hand were a `VStack(spacing: -2)`, `sleeveHeight + 6` high, turned about its top. */
    private fun arm(side: Pair<String, Double>): ArtNode {
        val (name, sign) = side
        val angle = if (isCheering) sign * 150 else sign * (10 + pose.sway * 0.6)
        val sleeveHeight = if (stage == ChildStage.BABY) 12.0 else 16.0
        return group(
            "arm.$name",
            listOf(
                shape(
                    "sleeve",
                    ArtShape.Capsule,
                    8.0,
                    sleeveHeight,
                    solid(clothes(stage, ChildStage.Clothes.SHADE)),
                    y = -3.0,
                ),
                shape(
                    "sleeveEdge",
                    ArtShape.Capsule,
                    8.0,
                    sleeveHeight,
                    ArtPaint.StrokeBorder(ink(HeroInk.INK, 0.12), ArtStroke(1.0)),
                    y = -3.0,
                ),
                shape(
                    "hand",
                    ArtShape.Circle,
                    8.0,
                    8.0,
                    solid(skin(skin, AvatarSkin.Part.BASE)),
                    y =
                        sleeveHeight / 2 - 1,
                ),
            ),
            x = sign * (torso.width / 2 + 1),
            y = torsoCentre - torso.height / 2 + 11,
            rotation = degrees(angle, y = -(sleeveHeight + 6) / 2),
        )
    }

    private fun head(): ArtNode =
        group(
            "head",
            SIDES.map { (name, side) ->
                shape(
                    "ear.$name",
                    ArtShape.Circle,
                    8.0,
                    8.0,
                    solid(skin(skin, AvatarSkin.Part.SHADE)),
                    x =
                        side * radius,
                )
            } + shape("face", ArtShape.Circle, radius * 2, radius * 2, solid(skin(skin, AvatarSkin.Part.BASE))),
            y = headCentre,
        )

    private fun face(): ArtNode {
        val parts =
            SIDES
                .flatMap { (name, side) ->
                    listOf(
                        group(
                            "eye.$name",
                            listOf(
                                shape("eye", ArtShape.Ellipse, 6.0, 7.0, solid(ink(HeroInk.INK))),
                                shape(
                                    "glint",
                                    ArtShape.Circle,
                                    2.0,
                                    2.0,
                                    solid(ink(HeroInk.HIGHLIGHT)),
                                    x = pose.look * 0.5 + 1,
                                    y = -1.5,
                                ),
                            ),
                            x = side * radius * 0.4,
                            y = 1.0,
                            scale = ArtScale(1.0, pose.eyeScale),
                        ),
                        shape(
                            "blush.$name",
                            ArtShape.Circle,
                            7.0,
                            5.0,
                            solid(ink(HeroInk.BLUSH, 0.5)),
                            x = side * radius * 0.62,
                            y = 8.0,
                        ),
                    )
                }.toMutableList()
        parts += mouth()
        // Above the mouth.
        if (ChildTrait.TOOTH in traits) {
            parts +=
                shape("tooth", ArtShape.RoundedRectangle(0.8), 3.0, 3.0, solid(ink(HeroInk.HIGHLIGHT)), y = 9.0)
        }
        return group("face", parts, y = headCentre)
    }

    /** The dummy on a baby without a smile or a tooth, else the mouth. */
    private fun mouth(): ArtNode =
        if (stage == ChildStage.BABY && ChildTrait.SMILE !in traits && ChildTrait.TOOTH !in traits) {
            group(
                "dummy",
                listOf(
                    shape("shield", ArtShape.Ellipse, 12.0, 7.0, solid(ink(HeroInk.TEAL))),
                    shape("ring", ArtShape.Circle, 4.0, 4.0, solid(ink(HeroInk.HIGHLIGHT))),
                ),
                y = 11.0,
            )
        } else {
            shape(
                "mouth",
                ArtShape.Mouth(if (isCheering) 1.0 else 0.0),
                9.0,
                6.0,
                solid(ink(HeroInk.INK, 0.85)),
                y = 10.0,
            )
        }

    // Accessories

    /**
     * The cone and the pompom were a `ZStack(alignment: .top)`, 16 × 19, turned about its bottom: the pompom's centre
     * 3 below the top, moved up 3.
     */
    private fun partyHat(): ArtNode =
        group(
            "partyHat",
            listOf(
                shape(
                    "cone",
                    ArtShape.Trapezoid(0.0),
                    16.0,
                    19.0,
                    gradient(ink(HeroInk.ORANGE), ink(HeroInk.GOLD)),
                ),
                shape("pompom", ArtShape.Circle, 6.0, 6.0, solid(ink(HeroInk.HIGHLIGHT)), y = -9.5),
            ),
            x = 4.0,
            y = headCentre - radius - 6,
            rotation = degrees(12 + pose.sway * 0.5, y = 9.5),
        )

    private fun teddy(): ArtNode {
        val wood = solid(ink(HeroInk.WOOD))
        return group(
            "teddy",
            SIDES.map { (name, side) ->
                shape("ear.$name", ArtShape.Circle, 6.0, 6.0, wood, x = side * 5, y = -8.0)
            } +
                listOf(
                    shape("head", ArtShape.Circle, 13.0, 13.0, wood, y = -3.0),
                    shape("body", ArtShape.Ellipse, 14.0, 15.0, wood, y = 8.0),
                    shape("eye", ArtShape.Circle, 2.0, 2.0, solid(ink(HeroInk.INK)), y = -3.0),
                ),
            x = torso.width / 2 + 4,
            y = torsoCentre + 6,
            rotation = degrees(-10 + pose.sway),
        )
    }

    // Hair

    /** Hair that hangs behind the head (ponytails, pigtails), drawn before it. */
    private fun hairBehind(): ArtNode? =
        when {
            stage == ChildStage.PRESCHOOLER && gender == ChildGender.GIRL -> {
                group(
                    "hairBehind",
                    SIDES.map { (name, side) ->
                        shape(
                            "pigtail.$name",
                            ArtShape.Capsule,
                            9.0,
                            18.0,
                            solid(hair),
                            x = side * (radius + 3),
                            y = -2.0,
                            rotation = degrees(side * (25 + pose.sway), y = -9.0),
                        )
                    },
                    y = headCentre,
                )
            }

            stage == ChildStage.KID && gender == ChildGender.GIRL -> {
                group(
                    "hairBehind",
                    listOf(
                        shape(
                            "ponytail",
                            ArtShape.Capsule,
                            12.0,
                            32.0,
                            solid(hair),
                            x = radius + 2,
                            y = -radius * 0.2,
                            rotation = degrees(28 + pose.sway, y = -16.0),
                        ),
                    ),
                    y = headCentre,
                )
            }

            else -> {
                null
            }
        }

    /** Hair over the head, centred on it. */
    private fun hairOnTop(): ArtNode {
        val parts =
            when (stage) {
                ChildStage.BABY -> {
                    if (gender == ChildGender.BOY) listOf(curl()) else listOf(curl(), bow())
                }

                ChildStage.TODDLER -> {
                    if (gender == ChildGender.BOY) {
                        listOf(cap(0.6)) +
                            listOf(-5.0, 0.0, 5.0).mapIndexed { index, x ->
                                shape(
                                    "tuft.$index",
                                    ArtShape.Capsule,
                                    4.0,
                                    8.0,
                                    solid(hair),
                                    x = x,
                                    y = -radius - 2,
                                    rotation = degrees(x * 3),
                                )
                            }
                    } else {
                        listOf(cap(0.6)) +
                            SIDES.map { (name, side) ->
                                shape(
                                    "bun.$name",
                                    ArtShape.Circle,
                                    11.0,
                                    11.0,
                                    solid(hair),
                                    x = side * (radius + 2),
                                    y = -radius * 0.6,
                                )
                            }
                    }
                }

                ChildStage.PRESCHOOLER, ChildStage.KID -> {
                    if (gender == ChildGender.BOY) boyHair() else girlHair()
                }
            }
        return group("hair", parts, y = headCentre)
    }

    private fun boyHair(): List<ArtNode> =
        listOf(
            cap(if (stage == ChildStage.KID) 0.9 else 0.75),
            shape(
                "fringe",
                ArtShape.Capsule,
                radius * 1.1,
                7.0,
                solid(hair),
                x = -3.0,
                y = -radius * 0.62,
                rotation = degrees(-12.0),
            ),
        )

    private fun girlHair(): List<ArtNode> =
        if (stage == ChildStage.PRESCHOOLER) {
            listOf(cap(0.8)) +
                SIDES.map { (name, side) ->
                    shape(
                        "clip.$name",
                        ArtShape.Circle,
                        4.0,
                        4.0,
                        solid(ink(HeroInk.GOLD)),
                        x = side * (radius + 1),
                        y = -radius * 0.45,
                    )
                }
        } else {
            listOf(
                cap(0.9),
                shape(
                    "band",
                    ArtShape.Capsule,
                    9.0,
                    4.0,
                    solid(ink(HeroInk.ORANGE)),
                    x = radius * 0.7,
                    y = -radius * 0.55,
                ),
            )
        }

    private fun curl(): ArtNode =
        shape(
            "curl",
            ArtShape.EllipseArc(0.1, 0.8),
            8.0,
            8.0,
            ArtPaint.Stroke(hair, ArtStroke(2.5, ArtStroke.Cap.ROUND)),
            y = -radius + 1,
        )

    /**
     * Two triangles pointing at each other. They were two `triangle.fill` symbols at 6 points in an
     * `HStack(spacing: -1)`: each glyph 6.2 × 5.6 in a frame 7.35 wide, so centred at ±(7.35 − 1) / 2.
     */
    private fun bow(): ArtNode {
        val orange = solid(ink(HeroInk.ORANGE))
        return group(
            "bow",
            listOf(
                shape("left", ArtShape.Trapezoid(0.0), 6.2, 5.6, orange, x = -3.2, rotation = degrees(90.0)),
                shape("right", ArtShape.Trapezoid(0.0), 6.2, 5.6, orange, x = 3.2, rotation = degrees(-90.0)),
            ),
            x = radius * 0.55,
            y = -radius * 0.7,
        )
    }

    /**
     * Hair covering the top of the head; [depth] is how far down the sides it reaches (0...1 of the radius). It was a
     * circle masked by a rectangle aligned to its top.
     */
    private fun cap(depth: Double): ArtNode {
        val side = radius * 2 + 3
        return shape(
            "cap",
            ArtShape.Circle,
            side,
            side,
            solid(hair),
            clip = ArtClip.Rect(0.0, 0.0, side, radius * (0.55 + depth * 0.45)),
        )
    }
}
