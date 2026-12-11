package app.dadsaga.data.photoanalysis

import app.dadsaga.domain.PhotoRegion
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** From a pair of eyes to a face's box, and the size a photo is looked at (ADR-0121 §2, §3). */
class EyeFaceTests {
    @Test
    fun `given eyes in an upright photo, when boxed, then the box is 2,4 eye distances wide and 2,8 tall`() {
        val region = EyeFace.region(EyePair(midX = 500.0, midY = 400.0, distance = 100.0), 1_000, 800, Turn.NONE)

        assertRegion(left = 0.38, top = 0.3625, width = 0.24, height = 0.35, region)
    }

    @Test
    fun `given eyes found in the photo turned clockwise, when boxed, then the box lies with its top to the left`() {
        // The photo is 1000 x 800, so the turned picture is 800 x 1000; the photo's (300, 600) is seen at (200, 300).
        val region = EyeFace.region(EyePair(midX = 200.0, midY = 300.0, distance = 100.0), 1_000, 800, Turn.CLOCKWISE)

        // Across the photo: from 1.1 eye distances left of the eyes (the forehead) to 1.7 right of them (the chin).
        assertRegion(left = 0.19, top = 0.6, width = 0.28, height = 0.3, region)
        assertInside(region, x = 300.0 / 1_000, y = 600.0 / 800)
    }

    @Test
    fun `given eyes found turned the other way, when boxed, then the box lies with its top to the right`() {
        // The photo's (700, 200) is seen at (200, 300) in the 800 x 1000 picture.
        val region =
            EyeFace.region(EyePair(midX = 200.0, midY = 300.0, distance = 100.0), 1_000, 800, Turn.COUNTERCLOCKWISE)

        assertRegion(left = 0.53, top = 0.1, width = 0.28, height = 0.3, region)
        assertInside(region, x = 700.0 / 1_000, y = 200.0 / 800)
    }

    @Test
    fun `given a face half out of the photo, when boxed with each turn, then only the part in the photo is left`() {
        val upright = EyeFace.region(EyePair(midX = 0.0, midY = 400.0, distance = 100.0), 1_000, 800, Turn.NONE)
        // Seen at the turned picture's top right corner: the photo's top left when turned clockwise, and its
        // bottom right when turned the other way.
        val seen = EyePair(midX = 750.0, midY = 50.0, distance = 100.0)
        val clockwise = EyeFace.region(seen, 1_000, 800, Turn.CLOCKWISE)
        val counterclockwise = EyeFace.region(seen, 1_000, 800, Turn.COUNTERCLOCKWISE)

        assertRegion(left = 0.0, top = 0.3625, width = 0.12, height = 0.35, upright)
        assertRegion(left = 0.0, top = 0.0, width = 0.22, height = 0.2125, clockwise)
        assertRegion(left = 0.78, top = 0.7875, width = 0.22, height = 0.2125, counterclockwise)
    }

    @Test
    fun `given eyes at each edge and corner, when boxed with any turn, then the box is cut to the photo`() {
        val places = listOf(0.0, 500.0, 1_000.0)
        for (turn in Turn.entries) {
            for (x in places) {
                for (y in places) {
                    val region = EyeFace.region(EyePair(x, y, distance = 300.0), 1_000, 1_000, turn)

                    assertTrue(
                        region.left >= 0 && region.top >= 0 && region.right <= 1 && region.bottom <= 1,
                        "$turn $x $y",
                    )
                    assertTrue(region.width > 0 && region.height > 0, "$turn $x $y")
                }
            }
        }
    }

    @Test
    fun `given eyes wholly outside the photo, when boxed, then the box is empty and still in the photo`() {
        val region = EyeFace.region(EyePair(midX = 5_000.0, midY = 5_000.0, distance = 10.0), 1_000, 800, Turn.NONE)

        assertRegion(left = 1.0, top = 1.0, width = 0.0, height = 0.0, region)
    }

    @Test
    fun `given a photo larger than the size, when fitted, then its longest side is the size and both sides are even`() {
        assertEquals(AnalysisSize(640, 480), AnalysisSize.fitting(4_000, 3_000, longestSide = 640))
        assertEquals(AnalysisSize(480, 640), AnalysisSize.fitting(3_000, 4_000, longestSide = 640))
        assertEquals(AnalysisSize(640, 426), AnalysisSize.fitting(1_999, 1_333, longestSide = 640))
    }

    @Test
    fun `given a photo smaller than the size, when fitted, then it is never made larger, only even`() {
        assertEquals(AnalysisSize(300, 200), AnalysisSize.fitting(300, 200, longestSide = 640))
        assertEquals(AnalysisSize(640, 478), AnalysisSize.fitting(641, 479, longestSide = 640))
        assertEquals(AnalysisSize(300, 200), AnalysisSize.fitting(301, 201, longestSide = 640))
    }

    @Test
    fun `given a photo of one pixel or a sliver, when fitted, then each side is at least two`() {
        assertEquals(AnalysisSize(2, 2), AnalysisSize.fitting(1, 1, longestSide = 640))
        assertEquals(AnalysisSize(2, 640), AnalysisSize.fitting(1, 2_000, longestSide = 640))
        assertEquals(AnalysisSize(2, 2), AnalysisSize.fitting(0, 0, longestSide = 640))
    }

    private fun assertRegion(
        left: Double,
        top: Double,
        width: Double,
        height: Double,
        region: PhotoRegion,
    ) {
        assertEquals(left, region.left, TOLERANCE)
        assertEquals(top, region.top, TOLERANCE)
        assertEquals(width, region.width, TOLERANCE)
        assertEquals(height, region.height, TOLERANCE)
    }

    private fun assertInside(
        region: PhotoRegion,
        x: Double,
        y: Double,
    ) = assertTrue(x in region.left..region.right && y in region.top..region.bottom)

    private companion object {
        const val TOLERANCE = 1e-12
    }
}
