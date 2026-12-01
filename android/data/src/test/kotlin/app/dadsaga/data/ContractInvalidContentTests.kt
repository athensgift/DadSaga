package app.dadsaga.data

import app.dadsaga.contractreplay.ContractReplay
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

/**
 * `contract/content/invalid/`: content both apps must refuse, each case with the error in its `expected.json`
 * (ADR-0084 §3). The Swift suite of the same name runs the same cases through its own loader and validator.
 *
 * The cases are the folders on disk, so a case the tool adds is replayed without an edit here.
 */
class ContractInvalidContentTests {
    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    fun `given an invalid case laid over the fixture catalog, when loading, then it is refused with its expected error`(
        invalidCase: String,
    ) {
        ContractReplay.check(golden(invalidCase)) {
            val expected = ContractCatalog.expectedError(invalidCase)
            assertEquals(code(invalidCase), expected["code"])

            val error = assertThrows<ContentDataError> { ContractCatalog.load(overlay = "invalid/$invalidCase") }

            assertEquals(expected, error.contract)
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    fun `given an invalid case, when reading its folder, then it holds only resource files unlike the catalog's`(
        invalidCase: String,
    ) {
        val files = ContractCatalog.files("invalid/$invalidCase")

        assertFalse(files.isEmpty())
        for (file in files) {
            assertTrue(file.removeSuffix(".json") in ContractCatalog.resources, file)
            assertFalse(ContractCatalog.isUnchanged(file, "invalid/$invalidCase"), file)
        }
    }

    /**
     * `missingResource` is packaging and `unknownLicence` is the film music: neither is content of the catalog. The
     * codes are written out, as in the Swift suite: an empty or a thinned listing fails here. A case that is pending
     * is left out, so a new error's case can wait for its port.
     */
    @Test
    fun `given the invalid cases, when listing their codes, then they are the errors listed here and a broken file`() {
        val pending = ContractReplay.pending()
        val replayed = cases().filterNot { golden(it) in pending }

        assertEquals(
            setOf(
                "agedBeforeBirth",
                "belowWorldAge",
                "duplicateID",
                "emptyGuide",
                "emptyText",
                "emptyTip",
                "gearInTwoTitles",
                "gearWithoutTitle",
                "invalidSkillCurve",
                "invalidTitleOrder",
                "invalidTitleThresholds",
                "invalidWorldAges",
                "invalidXP",
                "longTip",
                "misplacedBeforeBirthWorld",
                "missingAppearanceOption",
                "missingSkillCurve",
                "noWeeklyQuest",
                "unknownAppearanceOption",
                "unknownAudience",
                "unknownGear",
                "unknownSkill",
                "unknownWorld",
                "worldAgesNotInARow",
                "worldWithoutBoss",
                "worldWithoutQuest",
                "undecodable",
            ),
            replayed.map(::code).toSet(),
        )
    }

    companion object {
        /** Every folder of `contract/content/invalid/`: `<code>.<variant>`, or `<code>` alone. */
        @JvmStatic
        fun cases(): List<String> = ContractCatalog.cases("invalid")

        fun code(invalidCase: String): String = invalidCase.substringBefore('.')

        fun golden(invalidCase: String): String = "contract/content/invalid/$invalidCase/expected.json"
    }
}
