package app.dadsaga.contractreplay

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** The hero art's decimal text, as the Swift recorder writes it (ADR-0093 §4). */
class ContractNumbersTests {
    @Test
    fun `given Swift's shortest decimal text, when read, then the bits are the Double's`() {
        val cases =
            mapOf(
                "0.30000000000000004" to 0.1 + 0.2,
                "-10.35" to -10.35,
                "-9.450000000000001" to -9.0 * 1.05,
                "-0.0" to -0.0,
                "1e-05" to 1e-5,
                "5e-324" to Double.MIN_VALUE,
                "1.7976931348623157e+308" to Double.MAX_VALUE,
                "12" to 12.0,
            )

        cases.forEach { (text, value) ->
            assertEquals(value.toRawBits(), ContractNumbers.decimal(text).toRawBits(), text)
        }
    }

    @Test
    fun `given text Java reads and Swift never writes, when read, then it is refused`() {
        listOf(
            "NaN",
            "Infinity",
            "-Infinity",
            "inf",
            "0x1p3",
            "1.0d",
            "2f",
            " 1.0",
            "1.0 ",
            "+1.0",
            ".5",
            "1.",
            "1e400",
        ).forEach { text -> assertThrows<IllegalArgumentException>(text) { ContractNumbers.decimal(text) } }
    }

    @Test
    fun `given a fraction, when written as hex, then it is the 16 digits of its bits`() {
        assertEquals("3ff0000000000000", ContractNumbers.fractionText(1.0))
        assertEquals("8000000000000000", ContractNumbers.fractionText(-0.0))
        assertEquals("0000000000000001", ContractNumbers.hexText(1uL))
    }
}
