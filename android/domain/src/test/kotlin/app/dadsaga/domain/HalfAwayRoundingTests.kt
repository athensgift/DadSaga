package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Kotlin only: Swift's `.rounded()` is the standard library's. */
class HalfAwayRoundingTests {
    @Test
    fun `given halves, when rounding, then they go away from zero`() {
        assertEquals(listOf(1, 2, 3, 5), listOf(0.5, 1.5, 2.5, 4.5).map { it.roundedAwayFromZero() })
        assertEquals(listOf(-1, -2, -3), listOf(-0.5, -1.5, -2.5).map { it.roundedAwayFromZero() })
    }

    @Test
    fun `given anything else, when rounding, then it goes to the nearest`() {
        val values = listOf(0.0, 0.49999999999999994, 1.4999999999999998, 1.5000000000000002, -0.4, -2.6, 4_999.0)
        assertEquals(listOf(0, 0, 1, 2, 0, -3, 4_999), values.map { it.roundedAwayFromZero() })
    }
}
