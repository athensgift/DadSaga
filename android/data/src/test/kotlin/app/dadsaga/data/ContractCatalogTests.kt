package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.firstDifference
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/catalog/`: the frozen fixture catalog the rules are recorded on (ADR-0084 §3). The Swift suite of the
 * same name records `contract/content/catalog.json`; this one loads the same files with its own readers and mappers
 * and compares parsed values. The Swift suite's other tests are the fixture's own checklist and aren't replayed.
 */
class ContractCatalogTests {
    private fun parsed(json: String) = Json.parseToJsonElement(json)

    @Test
    fun `given the fixture catalog, when loading it, then it is what the recorded catalog holds`() {
        ContractReplay.check(ContractReplay.CATALOG) {
            // Loading validates too: the fixture must pass the validator as it is.
            val replayed = ContractCatalog.load().toContract()

            assertNull(firstDifference(parsed(Contract.text("content/catalog.json")), replayed))
        }
    }

    @Test
    fun `given the contract, when listing its files, then the fixture catalog and the cases are found`() {
        val files = Contract.files()

        assertTrue(ContractCatalog.resources.all { "catalog/$it.json" in files }, files.toString())
        assertTrue(files.any { it.startsWith("content/invalid/") } && files.any { it.startsWith("content/valid/") })
    }

    @Test
    fun `given a number and the same digits in quotes, when comparing parsed values, then they differ`() {
        assertNotEquals(parsed("""{"xp": 5}"""), parsed("""{"xp": "5"}"""))
        assertNotEquals(parsed("""{"isWeekly": true}"""), parsed("""{"isWeekly": "true"}"""))
        assertEquals(
            "$.xp: recorded as 5, replayed as \"5\"",
            firstDifference(parsed("""{"xp": 5}"""), parsed("""{"xp": "5"}""")),
        )
    }

    @Test
    fun `given keys in another order and other whitespace, when comparing parsed values, then they are equal`() {
        assertNull(firstDifference(parsed("""{"a": 1, "b": [1, 2]}"""), parsed("{\"b\":[1,2],\n\"a\":1}")))
    }

    @Test
    fun `given a list in another order, a missing key or a null, when comparing parsed values, then each is named`() {
        val recorded = parsed("""{"quests": [{"id": "a", "tip": {"steps": ["x", "y"]}}]}""")

        assertEquals(
            "$.quests[0].tip.steps[0]: recorded as \"x\", replayed as \"y\"",
            firstDifference(recorded, parsed("""{"quests": [{"id": "a", "tip": {"steps": ["y", "x"]}}]}""")),
        )
        assertEquals(
            "$.quests[0].tip: recorded as {\"steps\":[\"x\",\"y\"]}, missing from the replay",
            firstDifference(recorded, parsed("""{"quests": [{"id": "a"}]}""")),
        )
        assertEquals(
            "$.quests[0].tip: recorded as {\"steps\":[\"x\",\"y\"]}, replayed as null",
            firstDifference(recorded, parsed("""{"quests": [{"id": "a", "tip": null}]}""")),
        )
        assertEquals(
            "$.quests[0].max: not in the recorded file, replayed as 1",
            firstDifference(recorded, parsed("""{"quests": [{"id": "a", "tip": {"steps": ["x", "y"]}, "max": 1}]}""")),
        )
        assertEquals("$.quests: 1 recorded, 0 replayed", firstDifference(recorded, parsed("""{"quests": []}""")))
    }
}
