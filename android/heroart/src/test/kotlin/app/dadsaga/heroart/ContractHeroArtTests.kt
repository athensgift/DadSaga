package app.dadsaga.heroart

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractNumbers.decimal
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.bool
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.requireInt
import app.dadsaga.contractreplay.requireString
import app.dadsaga.designsystem.ColorPair
import app.dadsaga.heroart.HeroArtContract.entry
import app.dadsaga.heroart.HeroArtContract.swiftName
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtVector
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Locale

/**
 * Replays `contract/hero-art/` (ADR-0093 §4), which iOS's suite of the same name records: the dad's description over
 * 13 figures, the custom shapes' paths, and HeroArt's own colours. The numbers compare by bits.
 */
class ContractHeroArtTests {
    @Test
    fun `given the 13 figures, when described, then the description is the one recorded`() {
        ContractReplay.check(ContractReplay.HERO_ART_DAD) {
            val recorded = Contract.json("hero-art/geometry/dad.json")
            val metrics = recorded.getValue("metrics").jsonObject
            val canvas = HeroArtContract.numbers(metrics.requireString("canvas"), 2)
            assertEquals(
                listOf(HeroFigureArt.CANVAS.width, HeroFigureArt.CANVAS.height, HeroFigureArt.GROUND_INSET).map(::bits),
                (canvas + decimal(metrics.requireString("groundInset"))).map(::bits),
            )
            val figures = recorded.cases("figures")
            assertEquals(13, figures.size)
            figures.forEachIndexed { index, figure ->
                val name = "figure ${index + 1} (${figure.requireString("name")})"
                val built = HeroArtContract.normalised(figure(figure.getValue("inputs").jsonObject))
                val described = HeroArtContract.normalised(HeroArtContract.node(figure.getValue("figure").jsonObject))
                assertNull(HeroArtContract.firstDifference(described, built)?.let { "$name › $it" })
            }
        }
    }

    @Test
    fun `given the custom shapes in two rectangles each, when made into paths, then the paths are the ones recorded`() {
        ContractReplay.check(ContractReplay.HERO_ART_SHAPES) {
            val shapes = Contract.json("hero-art/geometry/shapes.json").cases("shapes")
            assertEquals(18, shapes.size)
            shapes.forEach { case ->
                val shape = HeroArtContract.shape(case.requireString("shape"))
                val rect = HeroArtContract.rect(case.requireString("rect"))
                val recorded =
                    case
                        .getValue(
                            "path",
                        ).jsonArray
                        .map { HeroArtContract.pathElement(it.jsonPrimitive.content) }

                assertEquals(recorded, HeroShapePaths.elements(shape, rect), "$shape in $rect")
            }
        }
    }

    @Test
    fun `given HeroArt's own colours, when listed, then they are the ones recorded`() {
        ContractReplay.check(ContractReplay.HERO_ART_PALETTE) {
            assertEquals(Contract.json("hero-art/palette.json"), palette())
        }
    }

    @Test
    fun `given two numbers equal but for their sign bit, when compared as the replay compares, then they differ`() {
        assertNotEquals(ArtVector(-0.0, 1.0), ArtVector(0.0, 1.0))
        assertEquals(ArtVector(decimal("-9.450000000000001"), 1.0), ArtVector(-9.0 * 1.05, 1.0))
    }

    private fun bits(value: Double): Long = value.toRawBits()

    /** A figure's inputs as the golden writes them, built as `HeroFigure` asks for it. */
    private fun figure(inputs: JsonObject): ArtNode {
        val features = inputs.getValue("features").jsonObject
        val pose = inputs.getValue("pose").jsonObject
        return HeroFigureArt.figure(
            style = entry(inputs.requireString("style")),
            skin = entry(inputs.requireString("skin")),
            features =
                HeroFeatures(
                    hair = entry(features.requireString("hair")),
                    hairColor = entry(features.requireString("hairColor")),
                    beard = entry(features.requireString("beard")),
                    glasses = entry(features.requireString("glasses")),
                ),
            equipment =
                HeroEquipment(
                    items = inputs.getValue("items").jsonArray.map { entry<HeroItem>(it.jsonPrimitive.content) },
                    medals = inputs.requireInt("medals"),
                ),
            pose =
                HeroPose(
                    bob = decimal(pose.requireString("bob")),
                    breath = decimal(pose.requireString("breath")),
                    eyeScale = decimal(pose.requireString("eyeScale")),
                    look = decimal(pose.requireString("look")),
                    sway = decimal(pose.requireString("sway")),
                    glow = decimal(pose.requireString("glow")),
                    pump = decimal(pose.requireString("pump")),
                ),
            isCheering = inputs.bool("isCheering"),
        )
    }

    /** `palette.json` as Kotlin's values write it: each colour `#RRGGBB`, light and dark. */
    private fun palette(): JsonObject {
        fun color(rgb: Int) = JsonPrimitive(String.format(Locale.ROOT, "#%06X", rgb))

        fun pair(pair: ColorPair) = JsonObject(mapOf("light" to color(pair.light), "dark" to color(pair.dark)))
        return JsonObject(
            mapOf(
                "skin" to
                    JsonObject(
                        AvatarSkin.entries.associate { tone ->
                            swiftName(tone) to
                                JsonObject(mapOf("base" to pair(tone.basePair), "shade" to pair(tone.shadePair)))
                        },
                    ),
                "hair" to JsonObject(HeroFeatures.HairColor.entries.associate { swiftName(it) to pair(it.pair) }),
                "naturalHair" to
                    JsonObject(
                        AvatarSkin.entries.associate { swiftName(it) to JsonPrimitive(swiftName(it.naturalHair)) },
                    ),
                "styleTint" to
                    JsonObject(HeroStyle.entries.associate { swiftName(it) to JsonPrimitive(swiftName(it.tintInk)) }),
            ),
        )
    }
}
