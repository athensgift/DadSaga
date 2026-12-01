package app.dadsaga.contractreplay

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Nothing under `contract/` goes unreplayed in silence (ADR-0083 §6). A pull request on the Swift side that records a
 * new golden either comes with its Kotlin replay or lists the file in `android/contract-pending.json`.
 */
class ContractCoverageTests {
    private val pending = ContractReplay.pending()

    /**
     * The inputs written by hand, the cases, which the two case suites list from the folders themselves, and, counted
     * with them, the hero art's reference images, checked by eye against the showcase (ADR-0094).
     */
    private fun isInputOrCase(file: String): Boolean =
        file == "README.md" ||
            listOf("catalog/", "content/invalid/", "content/valid/", "hero-art/reference/").any {
                file.startsWith(it)
            }

    @Test
    fun `given the contract's files, when listing them, then each is an input, a case, replayed, built or pending`() {
        val unreplayed =
            Contract
                .files()
                .filterNot(::isInputOrCase)
                .map { "contract/$it" }
                .filterNot {
                    it in ContractReplay.replayedFiles || it in ContractReplay.readByTheBuild || it in pending
                }

        assertEquals(
            emptyList<String>(),
            unreplayed,
            "No Kotlin test replays these. Replay each, or list it in android/contract-pending.json",
        )
    }

    @Test
    fun `given the files replayed, read by the build or pending, when looking for each, then it is there`() {
        for (golden in ContractReplay.replayedFiles + ContractReplay.readByTheBuild + pending) {
            assertTrue(
                ContractReplay.exists(golden),
                "$golden is replayed, built or pending, and isn't in the repository",
            )
        }
    }
}
