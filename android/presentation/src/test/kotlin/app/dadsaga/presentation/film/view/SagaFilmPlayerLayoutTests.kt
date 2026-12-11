package app.dadsaga.presentation.film.view

import app.dadsaga.presentation.film.SagaFilmFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** iOS's `SagaFilmPlayerLayoutTests`, without the fold. */
class SagaFilmPlayerLayoutTests {
    private fun size(
        format: SagaFilmFormat,
        width: Float,
        height: Float,
    ) = SagaFilmPlayerLayout.filmSize(format.aspectRatio, width, height, margin = 16f, readableWidth = 560f)

    @Test
    fun `a vertical film leaves room under it for sharing`() {
        val (width, height) = size(SagaFilmFormat.VERTICAL, width = 393f, height = 800f)
        assertEquals(800f * SagaFilmPlayerLayout.FILM_HEIGHT_SHARE, height, 0.01f)
        assertEquals(height * 9f / 16f, width, 0.01f)
    }

    @Test
    fun `a wide film fills the width on a phone`() {
        val (width, height) = size(SagaFilmFormat.WIDE, width = 393f, height = 800f)
        assertEquals(393f - 32f, width, 0.01f)
        assertEquals(width * 9f / 16f, height, 0.01f)
    }

    @Test
    fun `a wide film is no wider than a readable column`() {
        val (width, _) = size(SagaFilmFormat.WIDE, width = 1280f, height = 800f)
        assertEquals(560f, width, 0.01f)
    }

    @Test
    fun `no size before the sheet is measured, never negative`() {
        assertEquals(0f to 0f, size(SagaFilmFormat.VERTICAL, width = 0f, height = 0f))
        val (width, height) = size(SagaFilmFormat.WIDE, width = 10f, height = 800f)
        assertEquals(0f, width)
        assertEquals(0f, height)
    }
}
