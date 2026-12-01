package app.dadsaga.contractreplay

/** How the goldens write a number that must compare exactly (`contract/README.md`). */
object ContractNumbers {
    /**
     * 64 bits as 16 lowercase hex digits, zero-padded. Never `Long.toString(16)`, which writes a minus before a set
     * sign bit.
     */
    fun hexText(bits: ULong): String = bits.toString(radix = HEX).padStart(HEX, '0')

    /** The radix, and the digits 64 bits take in it. */
    private const val HEX = 16

    /**
     * A fraction as the 16 hex digits of its IEEE 754 bits, compared exactly; never a decimal, which Java and Swift
     * write differently.
     */
    fun fractionText(value: Double): String = hexText(value.toRawBits().toULong())

    /** Swift's `description` of a finite `Double`: an optional minus, digits, a fraction, an exponent. */
    private val decimalText = Regex("-?[0-9]+(\\.[0-9]+)?(e[-+]?[0-9]+)?")

    /**
     * The hero art's geometry (ADR-0093 §4): Swift's shortest decimal text of a `Double`, which reads back to the
     * same bits. `toDouble` rounds correctly; the pattern refuses the forms Java reads that aren't decimals (`NaN`,
     * `Infinity`, hex, a `d` or `f` suffix, spaces), so the parse is the bits Swift had. Kotlin never writes one.
     */
    fun decimal(text: String): Double {
        require(decimalText.matches(text)) { "Not Swift's decimal text of a finite Double: \"$text\"" }
        return text.toDouble().also { require(it.isFinite()) { "Out of a Double's range: \"$text\"" } }
    }
}
