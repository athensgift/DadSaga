package app.dadsaga.data

import app.dadsaga.application.AppLink
import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireString
import app.dadsaga.data.ContractValues.uuid
import app.dadsaga.domain.uuidString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/links.json`, recorded by the Swift suite of the same name: each link written as a URL to the byte and
 * read back, and URLs read as links or as none (ADR-0023), by RFC 3986 with each part decoded after splitting.
 */
class ContractAppLinkTests {
    private val recorded = Contract.json("links.json")

    @Test
    fun `given the link cases, when writing and reading each URL, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.LINKS) {
            assertNull(firstDifference(recorded, replayed(recorded, ::answer)))
        }
    }

    @Test
    fun `given the recorded file, when reading its sections, then each has cases`() {
        assertTrue(recorded.isNotEmpty())
        recorded.keys.forEach { assertTrue(recorded.cases(it).isNotEmpty(), it) }
    }

    private fun answer(
        section: String,
        case: JsonObject,
    ): JsonObject =
        when (section) {
            "urls" -> {
                val url = link(case.getValue("link").jsonObject).url
                case.answered(listOf("link"), "url" to json(url), "readBack" to AppLink.of(url)?.let(::json))
            }

            "reads" -> {
                case.answered(listOf("url"), "link" to AppLink.of(case.requireString("url"))?.let(::json))
            }

            else -> {
                error("No replay for the section $section")
            }
        }

    private fun link(json: JsonObject): AppLink {
        val childID = uuid(json.requireString("childID"))
        return when (val kind = json.requireString("kind")) {
            "quest" -> AppLink.Quest(json.requireString("id"), childID)
            "moment" -> AppLink.Moment(uuid(json.requireString("eventID")), childID)
            "child" -> AppLink.Child(childID)
            else -> error("Not a kind of link: $kind")
        }
    }

    private fun json(link: AppLink): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "kind" to
                json(
                    when (link) {
                        is AppLink.Quest -> "quest"
                        is AppLink.Moment -> "moment"
                        is AppLink.Child -> "child"
                    },
                ),
            "id" to json((link as? AppLink.Quest)?.id),
            "eventID" to json((link as? AppLink.Moment)?.eventID?.uuidString),
            "childID" to json(link.childID.uuidString),
        )
}
