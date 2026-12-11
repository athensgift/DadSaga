package app.dadsaga.data.photoanalysis

import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.data.photoanalysis.DrawnFaces.Drawn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * The analyzer measured on a phone, for the pull request (ADR-0121 §6): the time a photo takes at each size it could
 * be looked at, upright only and with the turned tries, and the most memory held (PSS) over the whole set. The photos
 * are made in the test at the size the store keeps one: a face, three, a face lying each way, and none, which costs
 * the most because every try runs.
 * Runs only when asked, in the test's own package, never the app's:
 * `./gradlew :data:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.measure=true
 * -Pandroid.testInstrumentationRunnerArguments.class=app.dadsaga.data.photoanalysis.PhotoAnalysisMeasurementTests`,
 * then `adb logcat -d -s PhotoMeasure`.
 */
@RunWith(AndroidJUnit4::class)
class PhotoAnalysisMeasurementTests {
    @Test
    fun givenPhotosAsTheStoreKeepsThem_whenLookedAtOnThisDevice_thenTheTimeAndMemoryAreLogged() =
        runBlocking<Unit> {
            assumeTrue(InstrumentationRegistry.getArguments().getString("measure") == "true")
            val photos = photos()
            val running = AtomicBoolean(true)
            val peakPss = AtomicInteger(0)
            val sampler =
                thread(name = "photo-measure") {
                    while (running.get()) {
                        peakPss.accumulateAndGet(Debug.MemoryInfo().also(Debug::getMemoryInfo).totalPss, ::maxOf)
                        SystemClock.sleep(SAMPLE_MS)
                    }
                }
            val pssBefore = Debug.MemoryInfo().also(Debug::getMemoryInfo).totalPss
            val nativeBefore = Debug.getNativeHeapAllocatedSize()
            for (side in SIDES) {
                for (turned in listOf(false, true)) {
                    val analyzer =
                        FaceDetectorPhotoAnalyzer(
                            side,
                            FaceDetectorPhotoAnalyzer.CONFIDENCE,
                            turned,
                            Dispatchers.Default,
                        )
                    val lines =
                        photos.map { (name, bytes) ->
                            val times =
                                List(ROUNDS) {
                                    val start = SystemClock.elapsedRealtimeNanos()
                                    val found = analyzer.faces(bytes).size
                                    (SystemClock.elapsedRealtimeNanos() - start) / NANOS_PER_MS to found
                                }
                            val sorted = times.map { it.first }.sorted()
                            "$name=${sorted[sorted.size / 2]}ms/${sorted.last()}ms(${times.last().second})"
                        }
                    Log.i(TAG, "side=$side turned=$turned median/worst(found) ${lines.joinToString(" ")}")
                }
                val analyzer =
                    FaceDetectorPhotoAnalyzer(side, FaceDetectorPhotoAnalyzer.CONFIDENCE, false, Dispatchers.Default)
                val start = SystemClock.elapsedRealtimeNanos()
                repeat(ROUNDS) { photos.forEach { (_, bytes) -> analyzer.decoded(bytes)?.recycle() } }
                val decode = (SystemClock.elapsedRealtimeNanos() - start) / NANOS_PER_MS / (ROUNDS * photos.size)
                Log.i(TAG, "side=$side decode alone, mean ${decode}ms")
            }
            running.set(false)
            sampler.join()
            val native = (Debug.getNativeHeapAllocatedSize() - nativeBefore) / BYTES_PER_KB
            Log.i(
                TAG,
                "photos=${photos.size} looks=${photos.size * ROUNDS * SIDES.size * 2} pssBefore=${pssBefore}kB " +
                    "peakPss=${peakPss.get()}kB nativeHeapGrowth=${native}kB",
            )
        }

    /** The set, each 2048 pixels on its longest side as the store keeps a photo (ADR-0089). */
    private fun photos(): List<Pair<String, ByteArray>> =
        listOf(
            "face" to DrawnFaces.jpeg(LONG, SHORT, listOf(Drawn(1_000f, 600f, 220f))),
            "portraitFace" to DrawnFaces.jpeg(SHORT, LONG, listOf(Drawn(760f, 800f, 260f))),
            "smallFace" to DrawnFaces.jpeg(LONG, SHORT, listOf(Drawn(1_500f, 500f, 90f))),
            "three" to
                DrawnFaces.jpeg(
                    LONG,
                    SHORT,
                    listOf(Drawn(400f, 700f, 150f), Drawn(1_000f, 600f, 170f), Drawn(1_600f, 720f, 160f)),
                ),
            "lyingLeft" to DrawnFaces.jpeg(LONG, SHORT, listOf(Drawn(1_000f, 760f, 240f, degrees = 90f))),
            "lyingRight" to DrawnFaces.jpeg(LONG, SHORT, listOf(Drawn(1_000f, 760f, 240f, degrees = -90f))),
            "none" to DrawnFaces.jpeg(LONG, SHORT, emptyList()),
            "nonePortrait" to DrawnFaces.jpeg(SHORT, LONG, emptyList()),
        )

    private companion object {
        const val TAG = "PhotoMeasure"
        val SIDES = listOf(480, 640, 1_024)
        const val ROUNDS = 5
        const val LONG = 2_048
        const val SHORT = 1_536
        const val SAMPLE_MS = 20L
        const val NANOS_PER_MS = 1_000_000
        const val BYTES_PER_KB = 1_024
    }
}
