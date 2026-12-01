package app.dadsaga.data

import app.dadsaga.contractreplay.ContractReplay
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

/**
 * `contract/content/valid/`: content both apps must accept, each case laid over the fixture catalog like an invalid
 * one. They are what a stricter port would wrongly refuse. The Swift suite of the same name loads the same cases.
 */
class ContractValidContentTests {
    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    fun `given a valid case laid over the fixture catalog, when loading, then it loads and passes validation`(
        validCase: String,
    ) {
        ContractReplay.check("contract/content/valid/$validCase") {
            val files = ContractCatalog.files("valid/$validCase")
            assertFalse(files.isEmpty())
            for (file in files) {
                assertTrue(file.removeSuffix(".json") in ContractCatalog.resources, file)
                assertFalse(ContractCatalog.isUnchanged(file, "valid/$validCase"), file)
            }

            ContractCatalog.load(overlay = "valid/$validCase")
        }
    }

    /** The cases are the folders on disk: an empty listing would pass the test above without loading anything. */
    @Test
    fun `given the valid cases, when listing their folders, then there are some`() {
        assertFalse(cases().isEmpty())
    }

    companion object {
        /** Every folder of `contract/content/valid/`. */
        @JvmStatic
        fun cases(): List<String> = ContractCatalog.cases("valid")
    }
}
