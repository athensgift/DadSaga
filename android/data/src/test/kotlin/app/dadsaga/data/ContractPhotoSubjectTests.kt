package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractNumbers.fractionText
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireString
import app.dadsaga.domain.PhotoFace
import app.dadsaga.domain.PhotoRegion
import app.dadsaga.domain.PhotoSubject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/photo-subject.json`, recorded by the Swift suite of the same name: for a photo's faces and salient
 * objects, which faces are near and what the film's camera frames (ADR-0047 §3, ADR-0121 §3). Android's detector
 * gives faces of no known age and no salient objects, which are among the cases.
 */
class ContractPhotoSubjectTests {
    private val recorded = Contract.json("rules/photo-subject.json")

    @Test
    fun `given the photos of the cases, when finding each one's subject, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.PHOTO_SUBJECT) {
            assertNull(firstDifference(recorded, replayed(recorded, ::answer)))
        }
    }

    @Test
    fun `given the recorded file, when reading its cases, then faces of every kind and photos with none are there`() {
        val cases = recorded.cases("cases")
        val ages = cases.flatMap { it.cases("faces") }.map { it.isChild() }.toSet()

        assertEquals(setOf("cases"), recorded.keys)
        assertEquals(setOf(true, false, null), ages)
        assertTrue(cases.any { it.cases("faces").isEmpty() && it.cases("salientObjects").isNotEmpty() })
        assertTrue(cases.any { "framing" !in it })
    }

    private fun answer(
        section: String,
        case: JsonObject,
    ): JsonObject {
        check(section == "cases") { "No replay for the section $section" }
        val faces = case.cases("faces").map { PhotoFace(region(it.getValue("region").jsonObject), it.isChild()) }
        val regions = faces.map { it.region }
        val framing = PhotoSubject.framing(faces, case.cases("salientObjects").map(::region))
        return case.answered(
            listOf("name", "faces", "salientObjects"),
            "foreground" to JsonArray(regions.map { json(PhotoSubject.isInForeground(it, regions)) }),
            "framing" to
                framing?.let {
                    JsonObject(mapOf("region" to json(it.region), "showsChild" to json(it.showsChild)))
                },
        )
    }

    /** A missing key when the device couldn't tell. */
    private fun JsonObject.isChild(): Boolean? = get("isChild")?.jsonPrimitive?.boolean

    private fun region(recorded: JsonObject): PhotoRegion =
        PhotoRegion.of(
            left = recorded.fraction("left"),
            top = recorded.fraction("top"),
            width = recorded.fraction("width"),
            height = recorded.fraction("height"),
        )

    /** A fraction as its bits (`contract/README.md`). */
    private fun JsonObject.fraction(key: String): Double =
        Double.fromBits(requireString(key).toULong(radix = 16).toLong())

    private fun json(region: PhotoRegion): JsonElement =
        JsonObject(
            listOf("left" to region.left, "top" to region.top, "width" to region.width, "height" to region.height)
                .associate { (key, value) -> key to checkNotNull(json(fractionText(value))) },
        )
}
