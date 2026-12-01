package app.dadsaga.contractreplay

import app.dadsaga.contractreplay.ContractReplay.Outcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.opentest4j.AssertionFailedError
import org.opentest4j.TestAbortedException

/** How a replay reads the pending list (ADR-0083 §6). */
class ContractReplayTests {
    @Test
    fun `given a golden, when its replay passes or fails, listed or not, then the result is the decision's`() {
        assertEquals(Outcome.PASSED, ContractReplay.outcome(listed = false, failed = false))
        assertEquals(Outcome.FAILED, ContractReplay.outcome(listed = false, failed = true))
        assertEquals(Outcome.PENDING, ContractReplay.outcome(listed = true, failed = true))
        assertEquals(Outcome.NO_LONGER_PENDING, ContractReplay.outcome(listed = true, failed = false))
    }

    @Test
    fun `given a pending list in the build's format, when reading it, then its goldens are named`() {
        val json =
            """
            [{"golden": "contract/rules/weekly.json", "pullRequest": 140},
             {"golden": "contract/content/catalog.json", "pullRequest": 141}]
            """.trimIndent()

        assertEquals(setOf("contract/rules/weekly.json", "contract/content/catalog.json"), ContractReplay.pending(json))
        assertEquals(emptySet<String>(), ContractReplay.pending("[]"))
    }

    @Test
    fun `given an unlisted golden, when its replay fails, then the failure is the test's`() {
        val failure =
            assertThrows<AssertionFailedError> {
                ContractReplay.check("contract/not-listed.json") { assertEquals(1, 2, "the replay") }
            }

        assertTrue(failure.message.orEmpty().startsWith("the replay"), failure.message)
    }

    @Test
    fun `given an unlisted golden, when its replay passes, then the test passes`() {
        ContractReplay.check("contract/not-listed.json") { }
    }

    @Test
    fun `given a listed golden, when its replay fails, then the test is skipped as pending`() {
        val skipped =
            assertThrows<TestAbortedException> {
                ContractReplay.check("contract/listed.json", pending = setOf("contract/listed.json")) {
                    assertEquals(1, 2, "the replay")
                }
            }

        assertTrue(skipped.message.orEmpty().contains("contract/listed.json is pending"), skipped.message)
    }

    @Test
    fun `given a listed golden, when its replay passes, then the test fails until it leaves the list`() {
        val failure =
            assertThrows<AssertionFailedError> {
                ContractReplay.check("contract/listed.json", pending = setOf("contract/listed.json")) { }
            }

        assertTrue(failure.message.orEmpty().contains("remove it from the list"), failure.message)
    }
}
