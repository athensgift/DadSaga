package app.dadsaga.data.persistence

import app.dadsaga.data.sagacopy.SagaCopyFixture
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.security.MessageDigest

/**
 * Kotlin only: the store Android 1.0 writes, opened by every later version (ADR-0088 §6, ADR-0083 §4). The file in
 * `src/test/resources/store/v1` was written on the JVM by the store code of Android 1.0.0 (1), the build promoted to
 * Play production: the copy fixture's saga (a family with a removed child, entries with photos and one by the
 * partner, an outfit, the kept title), saved whole and closed. It is never recorded again: its SHA-256 is pinned here.
 * A version 2 opens it through its `Migration`, and this test reads it back there. `SagaCopyFixture.copy.saga` is
 * this file's expected value as well as the copy's: a format 2 that changes it gives version 1 a saga of its own.
 */
class StoreV1FixtureTests {
    @TempDir
    lateinit var directory: File

    private val fixture = File("src/test/resources/store/v1/DadSaga.db")

    @Test
    fun `given the 1-0 store, when hashing it, then it is the file the 1-0 code wrote`() {
        val digest = MessageDigest.getInstance("SHA-256").digest(fixture.readBytes())

        assertEquals(STORE_SHA256, digest.joinToString("") { "%02x".format(it) })
    }

    @Test
    fun `given the 1-0 store, when this version opens it, then it reads the whole saga back`() =
        runTest {
            // A copy: opening a store may write to it, and the committed file stays as 1.0 left it.
            val file = storeFile(directory)
            fixture.copyTo(file)

            val read = LocalStore.at(file).wholeSaga.readAll()

            assertEquals(SagaCopyFixture.copy.saga, read)
        }

    private companion object {
        /** `shasum -a 256 DadSaga.db` of the file Android 1.0.0 (1)'s store code wrote. */
        const val STORE_SHA256 = "f5c9994e16d3a7f86336f73b1ab476847d2367b4cd5df8671a6b20a47c3e4b9c"
    }
}
