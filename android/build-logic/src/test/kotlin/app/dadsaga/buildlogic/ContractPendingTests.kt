package app.dadsaga.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class ContractPendingTests {
    private val oneGolden = """[{"golden": "contract/rules/weekly-quest.json", "pullRequest": 140}]"""

    @Test
    fun `given an empty list, when checked on any branch, then nothing is reported`() {
        assertEquals(emptyList<String>(), ContractPending.violations("[]", releasing = false))
        assertEquals(emptyList<String>(), ContractPending.violations("[]", releasing = true))
    }

    @Test
    fun `given the committed list, when checked, then it is well formed`() {
        val json = File("../contract-pending.json").readText()

        assertEquals(emptyList<String>(), ContractPending.violations(json, releasing = false))
    }

    @Test
    fun `given develop or a feature branch, when asked, then it is not an Android release`() {
        assertFalse(ContractPending.isAndroidRelease("refs/heads/develop", ""))
        assertFalse(ContractPending.isAndroidRelease("refs/pull/140/merge", "feature/android-weekly-quest"))
        assertFalse(ContractPending.isAndroidRelease(null, null))
    }

    @Test
    fun `given an Android release or hotfix branch, pushed or merging back, when asked, then it is a release`() {
        assertTrue(ContractPending.isAndroidRelease("refs/heads/release/android/1.0.0", ""))
        assertTrue(ContractPending.isAndroidRelease("refs/pull/200/merge", "release/android/1.0.0"))
        assertTrue(ContractPending.isAndroidRelease("refs/heads/hotfix/android/1.0.1", ""))
        assertTrue(ContractPending.isAndroidRelease("refs/pull/201/merge", "hotfix/android/1.0.1"))
    }

    @Test
    fun `given an iOS release or hotfix branch, when asked, then it is not an Android release`() {
        assertFalse(ContractPending.isAndroidRelease("refs/heads/release/ios/1.0.0", ""))
        assertFalse(ContractPending.isAndroidRelease("refs/heads/hotfix/ios/1.0.1", ""))
    }

    @Test
    fun `given a pending golden, when not releasing, then nothing is reported`() {
        assertEquals(emptyList<String>(), ContractPending.violations(oneGolden, releasing = false))
    }

    @Test
    fun `given a pending golden, when releasing, then the release is blocked`() {
        val violations = ContractPending.violations(oneGolden, releasing = true)

        assertEquals(1, violations.size)
        assertTrue(violations.single().contains("contract/rules/weekly-quest.json"))
    }

    @Test
    fun `given something that is not a list, when checked, then it is reported`() {
        assertEquals(1, ContractPending.violations("{}", releasing = false).size)
        assertEquals(1, ContractPending.violations("not json", releasing = false).size)
        assertEquals(1, ContractPending.violations("", releasing = false).size)
    }

    @Test
    fun `given an entry without its pull request, when checked, then it is reported`() {
        assertEquals(1, ContractPending.violations("""[{"golden": "contract/rules/a.json"}]""", releasing = false).size)
        assertEquals(1, ContractPending.violations("""["contract/rules/a.json"]""", releasing = false).size)
        assertEquals(
            1,
            ContractPending.violations("""[{"golden": "rules/a.json", "pullRequest": 1}]""", releasing = false).size,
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

        assertEquals(1, ContractPending.violations(json, releasing = false).size)
    }
}
