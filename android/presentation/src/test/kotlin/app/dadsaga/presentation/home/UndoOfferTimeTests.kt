package app.dadsaga.presentation.home

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

/** How long "Saved · Undo" stays (ADR-0100 §4). */
class UndoOfferTimeTests {
    @Test
    fun `given no TalkBack and no accessibility timeout, when offered, then it stays 6 seconds`() {
        assertEquals(6.seconds, UndoOfferTime.of(touchExploration = false) { it })
    }

    @Test
    fun `given TalkBack, when offered, then it stays 15 seconds`() {
        assertEquals(15.seconds, UndoOfferTime.of(touchExploration = true) { it })
    }

    @Test
    fun `given a longer accessibility timeout, when offered, then it stays that long, and never less than the rule`() {
        assertEquals(60.seconds, UndoOfferTime.of(touchExploration = true) { 60_000 })
        assertEquals(6.seconds, UndoOfferTime.of(touchExploration = false) { 1_000 })
    }
}
