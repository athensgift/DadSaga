package app.dadsaga

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.data.incoming.CachedIncomingPhotoFiles
import app.dadsaga.presentation.film.platform.SagaFilmShare
import app.dadsaga.presentation.film.rendering.SagaFilmRenderer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/**
 * The camera app's way in, through the container's own `incomingPhotos` and the manifest's `SharedFileProvider`
 * (ADR-0103 §3, §7): a shot's Uri is the provider's, a photo written through it as the camera app writes comes back as
 * a draft copy and leaves no file, and the provider maps nothing but `CameraShots/` and `SagaFilms/`; a made film is
 * shared through it, read back as the receiving app reads it (ADR-0123 §5). Run by hand on the emulator
 * (`./gradlew :app:connectedDebugAndroidTest`); `check` compiles it.
 */
@RunWith(AndroidJUnit4::class)
class SharedFileProviderDeviceTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val files = (context.applicationContext as DadSagaApplication).container.incomingPhotos
    private val shots = File(context.cacheDir, CachedIncomingPhotoFiles.CAMERA_SHOTS_FOLDER)

    private fun jpeg(): ByteArray {
        val bitmap = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888)
        val out = java.io.ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    @Test
    fun givenANewShot_whenMade_thenItsUriIsTheAppsOwnProvider() =
        runBlocking {
            val shot = files.newCameraShot()!!
            val uri = Uri.parse(shot.uri)

            assertEquals("content", uri.scheme)
            assertEquals("app.dadsaga.files", uri.authority)
            files.discard(shot)
        }

    @Test
    fun givenAPhotoWrittenThroughTheShotsUri_whenRead_thenItsDraftCopyAndNoFileStays() =
        runBlocking {
            val shot = files.newCameraShot()!!
            // As the camera app writes through its grant: the provider's "rwt", which makes the file.
            requireNotNull(
                context.contentResolver.openOutputStream(Uri.parse(shot.uri), "rwt"),
            ).use { it.write(jpeg()) }

            val draft = requireNotNull(files.cameraShot(shot))

            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(draft, 0, draft.size, options)
            assertEquals("image/jpeg", options.outMimeType)
            assertEquals(300, options.outWidth)
            assertFalse(shots.listFiles().orEmpty().any { it.name.startsWith(shot.id.toString().uppercase()) })
            assertNull(files.cameraShot(shot))
        }

    @Test
    fun givenAFileOutsideCameraShots_whenAskedForItsUri_thenTheProviderRefuses() {
        val picked =
            File(
                context.cacheDir,
                "${CachedIncomingPhotoFiles.PICKED_FOLDER}/A",
            ).apply { parentFile?.mkdirs() }
        val photos = File(context.filesDir, "MomentPhotos/A.jpg")
        val authority = SharedFileProvider.authority(context.packageName)

        assertThrows(IllegalArgumentException::class.java) { FileProvider.getUriForFile(context, authority, picked) }
        assertThrows(IllegalArgumentException::class.java) { FileProvider.getUriForFile(context, authority, photos) }
        assertTrue(FileProvider.getUriForFile(context, authority, File(shots, "B.jpg")).toString().endsWith("/B.jpg"))
    }

    @Test
    fun givenAMadeFilm_whenShared_thenTheChooserSendsTheProvidersUriAndItReadsBackWithItsNameAndSize() {
        val container = (context.applicationContext as DadSagaApplication).container
        val bytes = ByteArray(4096) { it.toByte() }
        val film =
            File(context.cacheDir, "${SagaFilmRenderer.FILMS_FOLDER}/${UUID.randomUUID()}/Άννα – DadSaga.mp4").apply {
                parentFile?.mkdirs()
                writeBytes(bytes)
            }
        try {
            val uri = container.sagaFilmUri(film)
            val chooser = SagaFilmShare.intent(uri, "Άννα – DadSaga")
            val send = requireNotNull(chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))

            assertEquals(SharedFileProvider.authority(context.packageName), uri.authority)
            assertEquals(Intent.ACTION_SEND, send.action)
            assertEquals("video/mp4", send.type)
            assertEquals(uri, send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
            assertEquals(uri, send.clipData?.getItemAt(0)?.uri)
            assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            assertArrayEquals(bytes, context.contentResolver.openInputStream(uri)?.use { it.readBytes() })
            context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                .use { cursor ->
                    assertTrue(requireNotNull(cursor).moveToFirst())
                    assertEquals("Άννα – DadSaga.mp4", cursor.getString(0))
                    assertEquals(bytes.size.toLong(), cursor.getLong(1))
                }
        } finally {
            film.parentFile?.deleteRecursively()
        }
    }
}
