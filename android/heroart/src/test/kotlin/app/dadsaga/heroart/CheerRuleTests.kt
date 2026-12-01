package app.dadsaga.heroart

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds

/** When an avatar cheers, as iOS's `cheer()` decides it (ADR-0094 §4). */
class CheerRuleTests {
    @Test
    fun `given a trigger's first value, when it is seen again, then no cheer starts`() {
        val rule = CheerRule(initialTrigger = 3)

        assertFalse(rule.triggered(3))
        assertFalse(rule.isCheering)
    }

    @Test
    fun `given a trigger, when it rises, then a cheer starts, and when it falls, none does`() {
        val rule = CheerRule(initialTrigger = 0)

        assertTrue(rule.triggered(1))
        assertTrue(rule.isCheering)
        rule.ended()
        assertFalse(rule.triggered(0))
        assertFalse(rule.isCheering)
    }

    @Test
    fun `given a cheer showing, when the trigger rises or the avatar is tapped, then it is ignored`() {
        val rule = CheerRule(initialTrigger = 0)
        rule.triggered(1)

        assertFalse(rule.triggered(2))
        assertFalse(rule.tapped())
        rule.ended()
        assertTrue(rule.tapped())
    }

    @Test
    fun `given a trigger lowered then raised again, when it rises from the lower value, then a cheer starts`() {
        val rule = CheerRule(initialTrigger = 5)

        assertFalse(rule.triggered(2))
        assertTrue(rule.triggered(3))
    }

    @Test
    fun `given a cheer, when its length is asked for, then it is iOS's under Reduce Motion`() {
        assertEquals(450.milliseconds, CheerRule.DURATION)
    }
}
