package app.dadsaga.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class ContractPendingTests {
    private val oneGolden = """[{"golden": "contract/rules/weekly-quest.json", "pullRequest": 140}]"""

    @Test
    fun `given an empty list, when checked on any branch, then nothing is reported`() {
        assertEquals(emptyList<String>(), ContractPending.violations("[]", null, null))
        assertEquals(emptyList<String>(), ContractPending.violations("[]", "refs/heads/release/android/1.0.0", null))
    }

    @Test
    fun `given the committed list, when checked, then it is well formed`() {
        val json = File("../contract-pending.json").readText()

        assertEquals(emptyList<String>(), ContractPending.violations(json, null, null))
    }

    @Test
    fun `given a pending golden, when checked on develop or a feature branch, then nothing is reported`() {
        assertEquals(emptyList<String>(), ContractPending.violations(oneGolden, "refs/heads/develop", ""))
        assertEquals(
            emptyList<String>(),
            ContractPending.violations(oneGolden, "refs/pull/140/merge", "feature/android-weekly-quest"),
        )
    }

    @Test
    fun `given a pending golden, when an Android release branch is pushed, then the release is blocked`() {
        val violations = ContractPending.violations(oneGolden, "refs/heads/release/android/1.0.0", "")

        assertEquals(1, violations.size)
        assertTrue(violations.single().contains("contract/rules/weekly-quest.json"))
    }

    @Test
    fun `given a pending golden, when an Android release branch merges back, then the release is blocked`() {
        assertEquals(1, ContractPending.violations(oneGolden, "refs/pull/200/merge", "release/android/1.0.0").size)
    }

    @Test
    fun `given a pending golden, when an iOS release branch is pushed, then nothing is reported`() {
        assertEquals(emptyList<String>(), ContractPending.violations(oneGolden, "refs/heads/release/ios/1.0.0", ""))
    }

    @Test
    fun `given something that is not a list, when checked, then it is reported`() {
        assertEquals(1, ContractPending.violations("{}", null, null).size)
        assertEquals(1, ContractPending.violations("not json", null, null).size)
        assertEquals(1, ContractPending.violations("", null, null).size)
    }

    @Test
    fun `given an entry without its pull request, when checked, then it is reported`() {
        assertEquals(1, ContractPending.violations("""[{"golden": "contract/rules/a.json"}]""", null, null).size)
        assertEquals(1, ContractPending.violations("""["contract/rules/a.json"]""", null, null).size)
        assertEquals(
            1,
            ContractPending.violations("""[{"golden": "rules/a.json", "pullRequest": 1}]""", null, null).size,
        )
    }

    @Test
    fun `given a golden listed twice, when checked, then it is reported`() {
        val json =
            """
            [
                {"golden": "contract/rules/a.json", "pullRequest": 1},
                {"golden": "contract/rules/a.json", "pullRequest": 2}
            ]
            """.trimIndent()

        assertEquals(1, ContractPending.violations(json, null, null).size)
    }
}
