package app.dadsaga.filmkit

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** When a failed film is put down to a full disk: Swift's `FilmFailureTests.outOfSpace`, as far as a JVM can go. */
class FilmEncoderTests {
    @Test
    fun `given a folder with room and one that isn't there, when a film fails in it, then neither is a full disk`(
        @TempDir folder: File,
    ) {
        assertFalse(FilmEncoder.isFull(folder))
        assertFalse(FilmEncoder.isFull(File(folder, "missing")))
        assertFalse(FilmEncoder.isFull(null))
    }
}
