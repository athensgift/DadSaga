package app.dadsaga.data.sagacopy

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

/**
 * The Swift core's `SagaCopyV1FixtureTests`: every later version reads format 1 (ADR-0090 §8). The file in
 * `src/test/resources/sagacopy/v1` was written by the build that changed format 1 last. Until the first Play
 * production release format 1 changes in place, and the pull request that changes it records the file again:
 * `DADSAGA_RECORD_COPY_FIXTURE=1 ./gradlew :data:testDebugUnitTest --tests '*SagaCopyV1FixtureTests' --rerun`.
 * From that release it is never recorded again.
 */
class SagaCopyV1FixtureTests {
    @Test
    fun `given the format-1 copy, when reading it, then it is the saga it was made from, its photos byte for byte`() {
        // Read where it is committed, not from the build's copy, so a recording is read in the same run.
        val file = File("src/test/resources/${SagaCopyFixture.FOLDER}/copy.zip")
        if (System.getenv("DADSAGA_RECORD_COPY_FIXTURE") == "1") file.writeBytes(CopyFiles.written())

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
}
