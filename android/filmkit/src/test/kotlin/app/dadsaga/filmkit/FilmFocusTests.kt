package app.dadsaga.filmkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

/** The Swift core's `FilmFocusTests`: the closest camera that keeps a part of a photo whole (ADR-0047 §3). */
class FilmFocusTests {
    private val wide = FilmSpec(1920, 1080)

    @Test
    fun `given a small focus, when finding the closest camera, then it zooms no further than the limit, on it`() {
        val camera = FilmCamera.closest(FilmRegion(0.4, 0.3, 0.1, 0.1), 1000.0, 1000.0, wide, 1.4)

        // The square photo is narrower than the wide frame: it stays in the middle across. Down, the camera goes as
        // high as it can without the photo's top edge coming into the frame.
        assertEquals(1.4, camera.zoom)
        assertEquals(0.5, camera.centerX)
        assertTrue(abs(camera.centerY - 0.5 / 1.4) < 1e-9)
    }

    @Test
    fun `given a focus taller than the close-up shows, when finding the camera, then the zoom is lowered to fit it`() {
        val focus = FilmRegion(0.3, 0.02, 0.2, 0.95)

        val camera = FilmCamera.closest(focus, 2000.0, 1000.0, wide, 1.4)
        val seenDown = 1080.0 / (1000 * 0.96) / camera.zoom

        assertTrue(camera.zoom > 1 && camera.zoom < 1.4)
        assertTrue(camera.centerY - seenDown / 2 <= focus.top + 1e-9)
        assertTrue(camera.centerY + seenDown / 2 >= focus.top + focus.height - 1e-9)
    }

    @Test
    fun `given a focus at the photo's edge, when finding the camera, then the edge stays out of the frame`() {
        val focus = FilmRegion(0.9, 0.9, 0.08, 0.08)

        val camera = FilmCamera.closest(focus, 1920.0, 1080.0, wide, 1.4)
        val half = 1 / camera.zoom / 2

        assertEquals(1.4, camera.zoom)
        assertTrue(abs(camera.centerX - (1 - half)) < 1e-9 && abs(camera.centerY - (1 - half)) < 1e-9)
        assertTrue(camera.centerX + half >= focus.left + focus.width)
    }

    @Test
    fun `given a tall photo in a wide frame, when finding the camera, then its sides stay in the frame`() {
        val camera = FilmCamera.closest(FilmRegion(0.05, 0.2, 0.1, 0.1), 600.0, 1200.0, wide, 1.4)

        // The photo is half as wide as the frame shows across, even zoomed in: it stays in the middle across.
        assertEquals(0.5, camera.centerX)
        assertTrue(abs(camera.centerY - 0.5 / 1.4) < 1e-9)
    }
}
