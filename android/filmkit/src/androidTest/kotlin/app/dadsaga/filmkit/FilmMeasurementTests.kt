package app.dadsaga.filmkit

import android.media.MediaFormat
import android.os.Debug
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.concurrent.thread

/**
 * One film measured on a phone, for the pull request (ADR-0118 §6): how long it takes, the most memory it holds (PSS,
 * and the dma-bufs PSS leaves out: hardware bitmaps and the encoder's buffers), the warmest thermal status, and how
 * many frames went missing, with music under it (ADR-0119 §6).
 * Runs only when asked, in the test's own package, never the app's:
 * `./gradlew :filmkit:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.measure=true
 * -Pandroid.testInstrumentationRunnerArguments.class=app.dadsaga.filmkit.FilmMeasurementTests`, then
 * `adb logcat -d -s FilmMeasure`.
 */
@RunWith(AndroidJUnit4::class)
class FilmMeasurementTests {
    @Test
    fun givenTheGoldensLongestFilm_whenWrittenOnThisDevice_thenItsTimeMemoryHeatAndLossesAreLogged() =
        runBlocking<Unit> {
            assumeTrue(InstrumentationRegistry.getArguments().getString("measure") == "true")
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val (name, clips) = TestFilms.longestGoldenFilm()
            // Music as the shortest bundled track is (ADR-0052): 132 s of AAC at 44.1 kHz, made before the clock
            // starts.
            val tone = TestTones.m4a(File(context.cacheDir, "measured.m4a"), MUSIC_SECONDS, 440.0)
            val timeline = TestFilms.timeline(clips, music = FilmMusic(MusicSource.of(tone), fadeOutSeconds = 3.0))
            val file = File(context.cacheDir, "measured.mp4")
            val power = context.getSystemService(PowerManager::class.java)
            var running = true
            var peakPss = 0
            var peakDmabuf = 0L
            var peakBoth = 0L
            var warmest = power.currentThermalStatus
            val sampler =
                thread(name = "film-measure") {
                    while (running) {
                        val memory = Debug.MemoryInfo().also(Debug::getMemoryInfo)
                        val dmabuf = dmabufKilobytes()
                        peakPss = maxOf(peakPss, memory.totalPss)
                        peakDmabuf = maxOf(peakDmabuf, dmabuf)
                        peakBoth = maxOf(peakBoth, memory.totalPss + dmabuf)
                        warmest = maxOf(warmest, power.currentThermalStatus)
                        SystemClock.sleep(SAMPLE_MS)
                    }
                }
            val encoder = FilmEncoder(TestFilms.marker)
            val start = SystemClock.elapsedRealtime()
            encoder.encode(timeline, file)
            val seconds = (SystemClock.elapsedRealtime() - start) / 1000.0
            running = false
            sampler.join()
            val film = TestFilms.readBack(file)
            val sound = TestTones.audioTrack(file).format.getLong(MediaFormat.KEY_DURATION) / 1_000_000.0
            val lost = (0 until timeline.frameCount).count { it !in film.numbers.toSet() }
            Log.i(
                TAG,
                "film=$name frames=${timeline.frameCount} filmSeconds=${timeline.frameCount / 30.0} " +
                    "madeIn=${"%.1f".format(seconds)}s peakPssMB=${peakPss / 1024} peakDmabufMB=${peakDmabuf / 1024} " +
                    "peakPssPlusDmabufMB=${peakBoth / 1024} warmestThermal=$warmest lost=$lost " +
                    "written=${film.numbers.size} redrawn=${encoder.redrawn} fileMB=${file.length() / 1_048_576} " +
                    "soundSeconds=${"%.3f".format(sound)}",
            )
            file.delete()
            tone.delete()
        }

    /** The dma-bufs this process holds, from its own fdinfo, each counted once. */
    private fun dmabufKilobytes(): Long =
        runCatching {
            File("/proc/self/fdinfo")
                .listFiles()
                .orEmpty()
                .mapNotNull { info -> runCatching { info.readLines() }.getOrNull()?.let { info.name to it } }
                .filter { (_, lines) -> lines.any { it.startsWith("exp_name") } }
                .distinctBy { (name, lines) -> lines.firstOrNull { it.startsWith("ino") } ?: name }
                .sumOf { (_, lines) ->
                    lines
                        .first { it.startsWith("size") }
                        .substringAfter(':')
                        .trim()
                        .toLong()
                }.div(1024)
        }.getOrDefault(-1)

    private companion object {
        const val TAG = "FilmMeasure"
        const val SAMPLE_MS = 500L
        const val MUSIC_SECONDS = 132.0
    }
}
