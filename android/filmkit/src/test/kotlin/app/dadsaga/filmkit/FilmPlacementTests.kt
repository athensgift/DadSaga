package app.dadsaga.filmkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Where photos, backdrops and cards go in the frame: the placement tests of the Swift core's `FilmPictureTests`. */
class FilmPlacementTests {
    private val tall = FilmSpec.VERTICAL
    private val wide = FilmSpec.WIDE

    @Test
    fun `given a tall photo gliding to one side, while narrower than the film, then it stays in the middle`() {
        val camera = FilmCamera(1.12, 0.1, 0.5)

        val placement = FilmPlacement.photo(600, 1200, wide, camera)

        val width = 600 * placement.scale
        assertTrue(width < wide.width)
        assertEquals((wide.width - width) / 2, placement.left, 1e-9)
    }

    @Test
    fun `given a photo larger than the frame aimed at its corner, when placed, then its edge stays out`() {
        val placement = FilmPlacement.photo(1080, 1920, tall, FilmCamera(1.4, 1.0, 1.0))

        assertEquals(1.4, placement.scale, 1e-9)
        assertEquals(tall.width - 1080 * 1.4, placement.left, 1e-9)
        assertEquals(tall.height - 1920 * 1.4, placement.top, 1e-9)
    }

    @Test
    fun `given a photo above its point, when placed from the top, then the point lands at the frame's centre`() {
        val placement = FilmPlacement.photo(1080, 1920, tall, FilmCamera(2.0, 0.5, 0.4))

        // 40% down the photo is the frame's middle: the y-up rule of Core Image, measured from the top.
        assertEquals(tall.height / 2.0, placement.top + 0.4 * 1920 * placement.scale, 1e-9)
    }

    @Test
    fun `given a square card in a tall film, when placed, then it fits the width, centred, and is not stretched`() {
        val placement = FilmPlacement.overlay(500, 500, tall)

        assertEquals(tall.width / 500.0, placement.scale, 1e-9)
        assertEquals(0.0, placement.left, 1e-9)
        assertEquals((tall.height - tall.width) / 2.0, placement.top, 1e-9)
    }

    @Test
    fun `given a card at the film's size, when placed, then it is drawn pixel for pixel`() {
        assertEquals(Placement(1.0, 0.0, 0.0), FilmPlacement.overlay(1080, 1920, tall))
    }

    @Test
    fun `given a tall photo in a wide film, when its backdrop is placed, then it fills the frame, centred`() {
        val placement = FilmPlacement.filling(600, 1200, wide)

        assertEquals(wide.width / 600.0, placement.scale, 1e-9)
        assertEquals(0.0, placement.left, 1e-9)
        assertEquals((wide.height - 1200 * placement.scale) / 2, placement.top, 1e-9)
    }
}
