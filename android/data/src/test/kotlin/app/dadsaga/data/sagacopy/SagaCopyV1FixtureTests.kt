package app.dadsaga.data.sagacopy

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File
import java.security.MessageDigest

/**
 * The Swift core's `SagaCopyV1FixtureTests`: every later version reads format 1 (ADR-0090 §8). The file in
 * `src/test/resources/sagacopy/v1` is the one format 1 was frozen with, which Android 1.0.0 (1), the build promoted to
 * Play production, reads and writes. It is never recorded again: its SHA-256 is pinned here, so a change to the file
 * fails whatever the read compares. A change to what a copy holds is format 2, with a fixture of its own.
 */
class SagaCopyV1FixtureTests {
    private val file = File("src/test/resources/${SagaCopyFixture.FOLDER}/copy.zip")

    @Test
    fun `given the format-1 copy, when hashing it, then it is the file format 1 was frozen with`() {
        val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes())

        assertEquals(COPY_SHA256, digest.joinToString("") { "%02x".format(it) })
    }

    /** The writer too: a copy this version makes of the same saga is that file, byte for byte, so 1.0 reads it. */
    @Test
    fun `given the fixture's saga, when this version writes a copy, then it is the format-1 file byte for byte`() {
        assertArrayEquals(file.readBytes(), CopyFiles.written())
    }

    @Test
    fun `given the format-1 copy, when reading it, then it is the saga it was made from, its photos byte for byte`() {
        val read = readCopy(file.readBytes())

        val adoptedIDs = read.adopted.keys.toList()
        val fixture = SagaCopyFixture.copy
        assertEquals(
            fixture.copy(saga = fixture.saga.replacingPhotoIDs(SagaCopyFixture.photoIDs.zip(adoptedIDs).toMap())),
            read.copy,
        )
        SagaCopyFixture.photoIDs.zip(adoptedIDs).forEach { (original, adopted) ->
            assertArrayEquals(SagaCopyFixture.photo(original), read.adopted.getValue(adopted))
        }
    }

    private companion object {
        /** `shasum -a 256 copy.zip` of the file committed with format 1, frozen with Android 1.0 (ADR-0090 §8). */
        const val COPY_SHA256 = "1448e671ea0457255459e19ac975eea4918d3bfac55880b3748c9d3269071746"
    }
}
