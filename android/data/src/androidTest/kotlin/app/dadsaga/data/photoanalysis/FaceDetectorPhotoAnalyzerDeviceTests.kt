package app.dadsaga.data.photoanalysis

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsaga.data.photoanalysis.DrawnFaces.Drawn
import app.dadsaga.domain.PhotoFace
import app.dadsaga.domain.PhotoRegion
import app.dadsaga.domain.PhotoSubject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.random.Random

/**
 * The platform's face detector on photos made in the test (ADR-0121 §6). What it finds differs by device, so a face is
 * checked by where its box is, never by its exact numbers.
 */
@RunWith(AndroidJUnit4::class)
class FaceDetectorPhotoAnalyzerDeviceTests {
    private val analyzer = FaceDetectorPhotoAnalyzer()

    @Test
    fun givenBytesThatArentAPhoto_whenLookedAt_thenNothingIsFoundAndNothingThrows() =
        runBlocking {
            val bytes = "not a photo".toByteArray()

            assertNull(analyzer.rating(bytes))
            assertTrue(analyzer.faces(bytes).isEmpty())
            assertTrue(analyzer.salientObjects(bytes).isEmpty())
            assertTrue(analyzer.faces(ByteArray(0)).isEmpty())
        }

    @Test
    fun givenAPhotoOfOneFace_whenLookedAt_thenThatFaceIsFoundWhereItIs() =
        runBlocking {
            val drawn = Drawn(midX = 600f, midY = 420f, eyeDistance = 150f)

            val faces = analyzer.faces(DrawnFaces.jpeg(WIDTH, HEIGHT, listOf(drawn)))

            assertEquals(1, faces.size)
            assertNull(faces.single().isChild)
            assertHolds(faces.single().region, drawn)
            // No rating and nothing salient: the platform has neither (ADR-0121 §1).
            assertNull(analyzer.rating(DrawnFaces.jpeg(WIDTH, HEIGHT, listOf(drawn))))
            assertTrue(analyzer.salientObjects(DrawnFaces.jpeg(WIDTH, HEIGHT, listOf(drawn))).isEmpty())
        }

    @Test
    fun givenAPhotoWithNoFace_whenLookedAt_thenNoneIsFoundUprightOrTurned() =
        runBlocking {
            assertTrue(analyzer.faces(jpeg(plain(WIDTH, HEIGHT))).isEmpty())
            assertTrue(analyzer.faces(jpeg(noise(WIDTH, HEIGHT))).isEmpty())
            assertTrue(analyzer.faces(jpeg(squareOnDark())).isEmpty())
        }

    @Test
    fun givenAPhotoOfSeveralFaces_whenLookedAt_thenEachIsFoundAndTheSubjectHoldsThemAll() =
        runBlocking {
            val drawn =
                listOf(
                    Drawn(midX = 300f, midY = 400f, eyeDistance = 110f),
                    Drawn(midX = 800f, midY = 330f, eyeDistance = 130f),
                    Drawn(midX = 1300f, midY = 430f, eyeDistance = 120f),
                )

            val faces = analyzer.faces(DrawnFaces.jpeg(WIDTH, HEIGHT, drawn))

            assertEquals(3, faces.size)
            drawn.forEach { face -> assertEquals(1, faces.count { holds(it.region, face) }) }
            val framing = PhotoSubject.framing(faces, salientObjects = emptyList())!!
            assertTrue(!framing.showsChild)
            drawn.forEach { assertHolds(framing.region, it) }
        }

    @Test
    fun givenAFaceLyingOnEitherSide_whenLookedAt_thenItIsFoundWithItsBoxLyingToo() =
        runBlocking {
            for (degrees in listOf(90f, -90f)) {
                // Off the photo's centre, so a box mirrored either way would miss it.
                val drawn = Drawn(midX = 500f, midY = 300f, eyeDistance = 150f, degrees = degrees)

                val faces = analyzer.faces(DrawnFaces.jpeg(WIDTH, HEIGHT, listOf(drawn)))

                assertEquals("turned $degrees", 1, faces.size)
                val region = faces.single().region
                assertHolds(region, drawn)
                // A lying face is wider than tall, in pixels; and its chin is on the side its turn puts it.
                assertTrue("turned $degrees", region.width * WIDTH > region.height * HEIGHT)
                val centre = (region.left + region.width / 2) * WIDTH
                assertTrue("turned $degrees", if (degrees > 0) centre < drawn.midX else centre > drawn.midX)
                // Up and down the photo the box is the face's width, even on both sides of the eyes.
                val middle = (region.top + region.height / 2) * HEIGHT
                assertTrue("turned $degrees", abs(middle - drawn.midY) < drawn.eyeDistance / 2)
            }
        }

    @Test
    fun givenAFaceLyingOnItsSide_whenTurnedTriesAreOff_thenItIsNotFound() =
        runBlocking {
            val upright =
                FaceDetectorPhotoAnalyzer(
                    FaceDetectorPhotoAnalyzer.LONGEST_SIDE,
                    FaceDetectorPhotoAnalyzer.CONFIDENCE,
                    triesTurned = false,
                    Dispatchers.Default,
                )
            val drawn = Drawn(midX = 800f, midY = 450f, eyeDistance = 150f, degrees = 90f)

            assertTrue(upright.faces(DrawnFaces.jpeg(WIDTH, HEIGHT, listOf(drawn))).isEmpty())
        }

    @Test
    fun givenPhotosOfOddAndTinySizes_whenLookedAt_thenNothingThrowsAndWhatIsFoundIsInThePhoto() =
        runBlocking {
            val photos =
                listOf(
                    jpeg(plain(1, 1)),
                    jpeg(plain(3, 1)),
                    jpeg(plain(641, 479)),
                    jpeg(plain(1, 2_000)),
                    DrawnFaces.jpeg(1_001, 751, listOf(Drawn(midX = 500f, midY = 300f, eyeDistance = 120f))),
                    DrawnFaces.jpeg(4_000, 3_000, listOf(Drawn(midX = 3_700f, midY = 400f, eyeDistance = 500f))),
                    png(transparent()),
                )

            val found: List<PhotoFace> = photos.flatMap { analyzer.faces(it) }

            found.forEach { face ->
                val region = face.region
                assertTrue(region.left >= 0 && region.top >= 0 && region.right <= 1 + EDGE && region.bottom <= 1 + EDGE)
            }
            // The face of the odd-sized photo and the one at the large photo's edge are both found.
            assertTrue(found.size >= 2)
        }

    @Test
    fun givenAPhotoBeingLookedAt_whenCancelled_thenOnlyTheCancellationComesBackAndTheNextLookIsWhole() =
        runBlocking {
            val drawn = Drawn(midX = 600f, midY = 420f, eyeDistance = 150f)
            val photo = DrawnFaces.jpeg(WIDTH, HEIGHT, listOf(drawn))

            repeat(CANCELLED_LOOKS) { round ->
                val looking = async(Dispatchers.Default) { analyzer.faces(photo) }
                delay(round.toLong())
                looking.cancel()
                val thrown = runCatching { looking.await() }.exceptionOrNull()
                assertTrue("$thrown", thrown == null || thrown is CancellationException)
            }

            assertEquals(1, analyzer.faces(photo).size)
        }

    private fun assertHolds(
        region: PhotoRegion,
        drawn: Drawn,
    ) = assertTrue("$region does not hold the eyes of $drawn", holds(region, drawn))

    /** Whether [region] holds the point between the drawn eyes and is about a face's size around it. */
    private fun holds(
        region: PhotoRegion,
        drawn: Drawn,
    ): Boolean {
        val x = drawn.midX / WIDTH.toDouble()
        val y = drawn.midY / HEIGHT.toDouble()
        val side = maxOf(region.width * WIDTH, region.height * HEIGHT)
        return x in region.left..region.right && y in region.top..region.bottom && side >= drawn.eyeDistance * 2
    }

    private fun plain(
        width: Int,
        height: Int,
    ): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(90, 120, 150)) }

    private fun noise(
        width: Int,
        height: Int,
    ): Bitmap {
        val random = Random(SEED)
        val pixels =
            IntArray(width * height) { Color.rgb(random.nextInt(256), random.nextInt(256), random.nextInt(256)) }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    /** iOS's own fixture: a bright square on dark. */
    private fun squareOnDark(): Bitmap =
        Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(20, 20, 24))
            val side = HEIGHT / 3
            val pixels = IntArray(side * side) { Color.rgb(250, 240, 200) }
            setPixels(pixels, 0, side, WIDTH / 2 - side / 2, HEIGHT / 2 - side / 2, side, side)
        }

    private fun transparent(): Bitmap = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888)

    private fun jpeg(bitmap: Bitmap): ByteArray = bytes(bitmap, Bitmap.CompressFormat.JPEG)

    private fun png(bitmap: Bitmap): ByteArray = bytes(bitmap, Bitmap.CompressFormat.PNG)

    private fun bytes(
        bitmap: Bitmap,
        format: Bitmap.CompressFormat,
    ): ByteArray =
        ByteArrayOutputStream()
            .also { bitmap.compress(format, QUALITY, it) }
            .toByteArray()
            .also { bitmap.recycle() }

    private companion object {
        const val WIDTH = 1_600
        const val HEIGHT = 900
        const val QUALITY = 92
        const val SEED = 20_261_211
        const val EDGE = 1e-9
        const val CANCELLED_LOOKS = 12
    }
}
