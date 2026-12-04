package app.dadsaga.presentation.shared

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The viewer's pages and counter, iOS's `PhotoViewerLabels` tests on `LocalizedText` (ADR-0103 §12). */
class PhotoViewerContentTests {
    private val entry = LocalizedText.Verbatim("First steps")
    private val sources = listOf("a", "b", "c").map { PhotoSource.Stored(it) }

    @Test
    fun `given three photos, when opened, then each page is labelled with its place and the entry`() {
        val content = PhotoViewerContent.of(entry, sources, startingAt = 1)
        assertEquals(1, content.startIndex)
        assertEquals(
            LocalizedText.Joined(listOf(Strings.photoOf(2, 3), entry), ", "),
            content.pages[1].label,
        )
        assertEquals(listOf(0, 1, 2), content.pages.map { it.id })
        assertEquals("2 / 3", content.counter(1))
    }

    @Test
    fun `given an index past the end, when opened, then it opens at the last`() {
        assertEquals(2, PhotoViewerContent.of(entry, sources, startingAt = 7).startIndex)
        assertEquals(0, PhotoViewerContent.of(entry, sources, startingAt = -1).startIndex)
        assertEquals(0, PhotoViewerContent.of(entry, emptyList(), startingAt = 3).startIndex)
    }

    @Test
    fun `given one photo, when shown, then there is no counter`() {
        assertNull(PhotoViewerContent.of(entry, sources.take(1)).counter(0))
    }

    @Test
    fun `given a count, when described, then none says nothing`() {
        assertNull(photoCountText(0))
        assertEquals(Strings.photosCount(3), photoCountText(3))
    }
}

/** iOS's `fillingPixelSize` and `WholePhoto.frameRatio`. */
class PhotoFillTests {
    @Test
    fun `given a square of 192 pixels, when a photo fills it, then it is asked large enough for a 16 by 9 photo`() {
        assertEquals(342, PhotoFill.pixelSize(192))
        assertEquals(0, PhotoFill.pixelSize(0))
    }

    @Test
    fun `given a photo's shape, when framed, then it stays between 4 by 5 and 16 by 9, 4 by 3 while unknown`() {
        assertEquals(4f / 5f, WholePhotoFrame.ratio(0.3f))
        assertEquals(16f / 9f, WholePhotoFrame.ratio(3f))
        assertEquals(1f, WholePhotoFrame.ratio(1f))
        assertEquals(4f / 3f, WholePhotoFrame.ratio(null))
    }
}

/** The viewer's zoom (ADR-0103 §12). */
class PhotoZoomTests {
    @Test
    fun `given a scale, when clamped, then it stays between 1 and 4`() {
        assertEquals(1f, PhotoZoom.clampScale(0.5f))
        assertEquals(4f, PhotoZoom.clampScale(9f))
        assertEquals(2.5f, PhotoZoom.clampScale(2.5f))
    }

    @Test
    fun `given a double tap, when at 1, then it zooms to 2, else back to 1`() {
        assertEquals(2f, PhotoZoom.afterDoubleTap(1f))
        assertEquals(1f, PhotoZoom.afterDoubleTap(3f))
        assertFalse(PhotoZoom.isZoomed(1f))
        assertTrue(PhotoZoom.isZoomed(1.01f))
    }

    @Test
    fun `given a pan, when clamped, then the photo never leaves an edge uncovered`() {
        val viewport = Size(1000f, 2000f)
        val content = Size(1000f, 750f)
        assertEquals(Offset.Zero, PhotoZoom.clampOffset(Offset(300f, 300f), 1f, viewport, content))
        // At 2x: 2000 x 1500, so 500 each way across and none up or down (1500 < 2000).
        assertEquals(Offset(500f, 0f), PhotoZoom.clampOffset(Offset(900f, 300f), 2f, viewport, content))
        val inside = PhotoZoom.clampOffset(Offset(-200f, -300f), 2f, viewport, content)
        // Compared by component: an Offset packs its floats, and -0 isn't 0 there.
        assertEquals(-200f, inside.x)
        assertEquals(0f, inside.y, 0f)
    }
}
