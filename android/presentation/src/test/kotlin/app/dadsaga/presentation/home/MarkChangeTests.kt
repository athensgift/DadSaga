package app.dadsaga.presentation.home

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** A mark rises gently only after a celebration, and snaps to any other change (ADR-0059 §2, ADR-0100 §5). */
class MarkChangeTests {
    @Test
    fun `given a mark that rose after a celebration, when drawn, then it rises`() {
        assertEquals(MarkChange.RISE, markChange(drawnRises = 2, rises = 3))
    }

    @Test
    fun `given a growth that changed with no rise, an Undo's or a deletion's, when drawn, then it snaps`() {
        assertEquals(MarkChange.SNAP, markChange(drawnRises = 3, rises = 3))
    }

    @Test
    fun `given fewer rises than drawn, a new view model's, when drawn, then it snaps`() {
        assertEquals(MarkChange.SNAP, markChange(drawnRises = 3, rises = 0))
    }
}
