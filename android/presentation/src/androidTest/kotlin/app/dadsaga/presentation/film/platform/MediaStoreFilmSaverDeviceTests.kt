package app.dadsaga.presentation.film.platform

import android.content.ContentResolver
import android.content.ContentUris
import android.os.Bundle
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.presentation.film.SagaFilmSaveResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.util.UUID

/**
 * Saving a made film to the gallery (ADR-0123 §6): one published row in the shared Movies/DadSaga, its bytes the
 * film's, owned by the app and asked of no permission (the test package holds none); a second film of the same name is
 * another row; a cancelled save leaves none, pending or not. Each test deletes the rows it made. Run by hand on the
 * emulator (`./gradlew :presentation:connectedDebugAndroidTest`); `check` compiles it.
 */
@RunWith(AndroidJUnit4::class)
class MediaStoreFilmSaverDeviceTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val resolver = context.contentResolver
    private val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    private val name = "Test ${UUID.randomUUID()} – DadSaga"
    private val film = File(context.cacheDir, "$name.mp4").apply { writeBytes(ByteArray(BYTES) { it.toByte() }) }

    @After
    fun tidy() {
        rows().forEach { resolver.delete(ContentUris.withAppendedId(collection, it.id), null, null) }
        film.delete()
    }

    @Test
    fun givenAMadeFilm_whenSaved_thenOnePublishedRowInMoviesDadSagaHoldsItsBytes() =
        runBlocking {
            val result = MediaStoreFilmSaver(resolver).save(film, name)

            assertEquals(SagaFilmSaveResult.SAVED, result)
            val row = rows().single()
            assertEquals("$name.mp4", row.name)
            assertEquals("Movies/DadSaga/", row.path)
            assertEquals("video/mp4", row.mime)
            assertEquals(0, row.pending)
            assertEquals(BYTES.toLong(), row.size)
            val saved = resolver.openInputStream(ContentUris.withAppendedId(collection, row.id))?.use { it.readBytes() }
            assertArrayEquals(film.readBytes(), saved)
        }

    @Test
    fun givenAFilmSavedBefore_whenSavedAgain_thenAnotherRowAndNoneOverwritten() =
        runBlocking {
            val saver = MediaStoreFilmSaver(resolver)

            saver.save(film, name)
            saver.save(film, name)

            val rows = rows()
            assertEquals(2, rows.size)
            assertNotEquals(rows[0].name, rows[1].name)
        }

    @Test
    fun givenASaveUnderWay_whenCancelled_thenNoRowStays() =
        runBlocking {
            // A film that reads slowly, so the cancel lands halfway through the copy.
            val halfway = CompletableDeferred<Unit>()
            val saving = launch(Dispatchers.Default) { MediaStoreFilmSaver(resolver, slowly(halfway)).save(film, name) }
            halfway.await()
            saving.cancel()
            saving.join()

            assertEquals(emptyList<Row>(), rows())
        }

    @Test
    fun givenAFilmThatCantBeRead_whenSaved_thenItFailsAndNoRowStays() =
        runBlocking {
            val result = MediaStoreFilmSaver(resolver).save(File(context.cacheDir, "missing.mp4"), name)

            assertEquals(SagaFilmSaveResult.FAILED, result)
            assertEquals(emptyList<Row>(), rows())
        }

    private data class Row(
        val id: Long,
        val name: String,
        val path: String,
        val mime: String,
        val pending: Int,
        val size: Long,
    )

    /** This test's rows, published or pending. */
    private fun rows(): List<Row> {
        val query =
            Bundle().apply {
                putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?")
                putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf("$name%"))
                putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
            }
        val columns =
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.IS_PENDING,
                MediaStore.MediaColumns.SIZE,
            )
        return resolver.query(collection, columns, query, null).use { cursor ->
            buildList {
                while (cursor != null && cursor.moveToNext()) {
                    add(
                        Row(
                            cursor.getLong(0),
                            cursor.getString(1),
                            cursor.getString(2),
                            cursor.getString(3),
                            cursor.getInt(4),
                            cursor.getLong(5),
                        ),
                    )
                }
            }
        }
    }

    /** A film read a chunk at a time with a pause before each, which completes [halfway] once a chunk is read. */
    private fun slowly(halfway: CompletableDeferred<Unit>): (File) -> InputStream =
        { file ->
            object : FilterInputStream(file.inputStream()) {
                override fun read(
                    b: ByteArray,
                    off: Int,
                    len: Int,
                ): Int {
                    Thread.sleep(PAUSE_MILLIS)
                    return super.read(b, off, len).also { halfway.complete(Unit) }
                }
            }
        }

    private companion object {
        const val BYTES = 1024 * 1024
        const val PAUSE_MILLIS = 50L
    }
}
