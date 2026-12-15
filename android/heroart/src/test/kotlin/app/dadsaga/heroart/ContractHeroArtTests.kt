package app.dadsaga.heroart

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractNumbers.decimal
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.bool
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.requireInt
import app.dadsaga.contractreplay.requireString
import app.dadsaga.contractreplay.string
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
 * Replays `contract/hero-art/` (ADR-0093 §4, ADR-0094 §3), which iOS's suite of the same name records: the dad's
 * description over 45 figures, the children's over 40, the wardrobe's eight icons (ADR-0108 §6), the custom shapes'
 * paths, and HeroArt's own colours. The numbers compare by bits.
 */
class ContractHeroArtTests {
    @Test
    fun `given the 45 figures, when described, then the description is the one recorded`() {
        ContractReplay.check(ContractReplay.HERO_ART_DAD) {
            val recorded = Contract.json("hero-art/geometry/dad.json")
            assertEquals(setOf("metrics", "figures"), recorded.keys)
            val metrics = recorded.getValue("metrics").jsonObject
            HeroArtContract.requireStrings(metrics, setOf("canvas", "groundInset"))
            val canvas = HeroArtContract.numbers(metrics.requireString("canvas"), 2)
            assertEquals(
                listOf(HeroFigureArt.CANVAS.width, HeroFigureArt.CANVAS.height, HeroFigureArt.GROUND_INSET).map(::bits),
                (canvas + decimal(metrics.requireString("groundInset"))).map(::bits),
            )
            val figures = recorded.cases("figures")
            assertEquals(45, figures.size)
            figures.forEachIndexed { index, figure ->
                assertEquals(setOf("name", "inputs", "figure"), figure.keys)
                val name = "figure ${index + 1} (${figure.requireString("name")})"
                val built = HeroArtContract.normalised(figure(figure.getValue("inputs").jsonObject))
                val described = HeroArtContract.normalised(HeroArtContract.node(figure.getValue("figure").jsonObject))
                assertNull(HeroArtContract.firstDifference(described, built)?.let { "$name › $it" })
                // Whatever field the walk doesn't name.
                assertEquals(described, built, name)
            }
        }
    }

    @Test
    fun `given the 40 children, when described, then the description is the one recorded`() {
        ContractReplay.check(ContractReplay.HERO_ART_CHILDREN) {
            val recorded = Contract.json("hero-art/geometry/children.json")
            assertEquals(setOf("metrics", "figures"), recorded.keys)
            val metrics = recorded.getValue("metrics").jsonObject
            HeroArtContract.requireStrings(metrics, setOf("canvas", "groundInset"))
            val canvas = HeroArtContract.numbers(metrics.requireString("canvas"), 2)
            assertEquals(
                listOf(
                    ChildFigureArt.CANVAS.width,
                    ChildFigureArt.CANVAS.height,
                    ChildFigureArt.GROUND_INSET,
                ).map(::bits),
                (canvas + decimal(metrics.requireString("groundInset"))).map(::bits),
            )
            val figures = recorded.cases("figures")
            assertEquals(40, figures.size)
            figures.forEachIndexed { index, figure ->
                assertEquals(setOf("name", "inputs", "figure"), figure.keys)
                val name = "child ${index + 1} (${figure.requireString("name")})"
                val built = HeroArtContract.normalised(child(figure.getValue("inputs").jsonObject))
                val described = HeroArtContract.normalised(HeroArtContract.node(figure.getValue("figure").jsonObject))
                assertNull(HeroArtContract.firstDifference(described, built)?.let { "$name › $it" })
                assertEquals(described, built, name)
            }
        }
    }

    @Test
    fun `given the eight items, when drawn as the wardrobe's icons, then the description is the one recorded`() {
        ContractReplay.check(ContractReplay.HERO_ART_ITEMS) {
            val recorded = Contract.json("hero-art/geometry/items.json")
            assertEquals(setOf("metrics", "items"), recorded.keys)
            val metrics = recorded.getValue("metrics").jsonObject
            HeroArtContract.requireStrings(metrics, setOf("canvas"))
            assertEquals(
                listOf(HeroItemArt.CANVAS.width, HeroItemArt.CANVAS.height).map(::bits),
                HeroArtContract.numbers(metrics.requireString("canvas"), 2).map(::bits),
            )
            val items = recorded.cases("items")
            assertEquals(HeroItem.entries.map(::swiftName), items.map { it.requireString("name") })
            items.forEach { case ->
                assertEquals(setOf("name", "icon"), case.keys)
                val name = case.requireString("name")
                val built = HeroArtContract.normalised(HeroItemArt.icon(entry<HeroItem>(name)))
                val described = HeroArtContract.normalised(HeroArtContract.node(case.getValue("icon").jsonObject))
                assertNull(HeroArtContract.firstDifference(described, built)?.let { "$name › $it" })
                assertEquals(described, built, name)
            }
        }
    }

    @Test
    fun `given the custom shapes in two rectangles each, when made into paths, then the paths are the ones recorded`() {
        ContractReplay.check(ContractReplay.HERO_ART_SHAPES) {
            val shapes = Contract.json("hero-art/geometry/shapes.json").cases("shapes")
            assertEquals(18, shapes.size)
            shapes.forEach { case ->
                assertEquals(setOf("shape", "rect", "path"), case.keys)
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
    }

    @Test
    fun `given Swift's text of an inexact product, when read, then it is the product Kotlin computes`() {
        assertEquals(ArtVector(decimal("-9.450000000000001"), 1.0), ArtVector(-9.0 * 1.05, 1.0))
    }

    private fun bits(value: Double): Long = value.toRawBits()

    /** A figure's inputs as the golden writes them, built as `HeroFigure` asks for it. */
    private fun figure(inputs: JsonObject): ArtNode {
        assertEquals(setOf("style", "skin", "features", "items", "medals", "pose", "isCheering"), inputs.keys)
        val features = inputs.getValue("features").jsonObject
        HeroArtContract.requireStrings(features, setOf("hair", "hairColor", "beard", "glasses"))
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
            pose = pose(inputs.getValue("pose").jsonObject),
            isCheering = inputs.bool("isCheering"),
        )
    }

    /** A child's inputs as the golden writes them, traits in Swift's order. */
    private fun child(inputs: JsonObject): ArtNode {
        assertEquals(setOf("stage", "gender", "skin", "traits", "pose", "isCheering"), inputs.keys - "features")
        val traits = inputs.getValue("traits").jsonArray.map { entry<ChildTrait>(it.jsonPrimitive.content) }
        assertEquals(traits.sorted(), traits, "traits in Swift's order")
        return ChildFigureArt.figure(
            stage = entry(inputs.requireString("stage")),
            gender = entry(inputs.requireString("gender")),
            skin = entry(inputs.requireString("skin")),
            traits = traits.toSet(),
            pose = pose(inputs.getValue("pose").jsonObject),
            isCheering = inputs.bool("isCheering"),
            features = inputs["features"]?.jsonObject?.let(::childFeatures) ?: ChildFeatures.STANDARD,
        )
    }

    /** Only what is chosen has a key, and a child with nothing chosen has no features. */
    private fun childFeatures(features: JsonObject): ChildFeatures {
        assertNotEquals(emptySet<String>(), features.keys)
        HeroArtContract.requireStrings(
            features,
            features.keys.intersect(setOf("hair", "hairColor", "accessory", "glasses")),
        )
        return ChildFeatures(
            hair = features.string("hair")?.let { entry<ChildFeatures.Hair>(it) },
            hairColor = features.string("hairColor")?.let { entry<ChildFeatures.HairColor>(it) },
            accessory = features.string("accessory")?.let { entry<ChildFeatures.Accessory>(it) },
            glasses = features.string("glasses")?.let { entry<ChildFeatures.Glasses>(it) },
        )
    }

    private fun pose(pose: JsonObject): HeroPose {
        HeroArtContract.requireStrings(pose, setOf("bob", "breath", "eyeScale", "look", "sway", "glow", "pump"))
        return HeroPose(
            bob = decimal(pose.requireString("bob")),
            breath = decimal(pose.requireString("breath")),
            eyeScale = decimal(pose.requireString("eyeScale")),
            look = decimal(pose.requireString("look")),
            sway = decimal(pose.requireString("sway")),
            glow = decimal(pose.requireString("glow")),
            pump = decimal(pose.requireString("pump")),
        )
    }

    /** `palette.json` as Kotlin's values write it: each colour `#RRGGBB`, light and dark. */
    private fun palette(): JsonObject {
        fun color(rgb: Int) = JsonPrimitive(String.format(Locale.ROOT, "#%06X", rgb))

        fun pair(pair: ColorPair) = JsonObject(mapOf("light" to color(pair.light), "dark" to color(pair.dark)))

        fun clothes(stage: ChildStage) =
            JsonObject(ChildStage.Clothes.entries.associate { swiftName(it) to pair(stage.clothesPair(it)) })
        return JsonObject(
            mapOf(
                "clothes" to JsonObject(ChildStage.entries.associate { swiftName(it) to clothes(it) }),
                "skin" to
                    JsonObject(
                        AvatarSkin.entries.associate { tone ->
                            swiftName(tone) to
                                JsonObject(mapOf("base" to pair(tone.basePair), "shade" to pair(tone.shadePair)))
                        },
                    ),
                "hair" to JsonObject(HairTone.entries.associate { swiftName(it) to pair(it.pair) }),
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
