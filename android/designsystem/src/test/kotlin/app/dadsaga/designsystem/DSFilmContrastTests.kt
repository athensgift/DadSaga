package app.dadsaga.designsystem

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * ADR-0037 §2, as Swift's suite of the same name: a film card's words are readable on its dark ground and over any
 * photo. The margins tests come with the film's layout (4.4a).
 */
class DSFilmContrastTests {
    @Test
    fun `given each of the film's text colours, when it is on the card's ground, then it reaches AA`() {
        for (color in listOf(DSFilmInk.text, DSFilmInk.secondaryText, DSFilmInk.legendary, DSFilmInk.boss)) {
            assertTrue(WCAG.contrast(color, DSFilmInk.ground) >= WCAG.SMALL_TEXT, "${hex(color)} on the ground")
        }
    }

    @Test
    fun `given a white photo, when the scrim darkens it under the words, then the film's white text reaches AA`() {
        // The film mixes light: a black scrim leaves a white photo `1 − opacity` of its luminance, and white text has a
        // luminance of 1.
        assertTrue(DSFilmInk.scrim == BLACK && DSFilmInk.text == WHITE)
        val photo = 1 - DSFilmInk.scrimOpacity
        assertTrue((1 + 0.05) / (photo + 0.05) >= WCAG.SMALL_TEXT)
    }

    private companion object {
        const val BLACK = 0x000000
        const val WHITE = 0xFFFFFF
    }
}
