package app.dadsaga.presentation.film

import android.graphics.Color
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Debug
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.DefaultFindPhotoSubjectUseCase
import app.dadsaga.application.FindPhotoSubjectUseCase
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.data.photoanalysis.FaceDetectorPhotoAnalyzer
import app.dadsaga.domain.PhotoFraming
import app.dadsaga.domain.SagaFilmTiming
import app.dadsaga.filmkit.MusicSource
import app.dadsaga.presentation.film.rendering.SagaFilmRenderer
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * A whole saga film of a sample family made on a phone, for the pull request (ADR-0122 §8): Νίκος's first year, 91.5 s,
 * every kind of card, 21 photos of 2048 px (ten with faces) looked at by the platform's face detector one clip ahead,
 * and a 132 s track under it. Logs how long it takes, the most memory it holds (PSS and the dma-bufs PSS leaves out),
 * the warmest thermal status, the frames written against the timeline's, and the time the detector took.
 *
 * Runs only when asked, in the test's own package, never the app's:
 * `./gradlew :presentation:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.measure=true
 * -Pandroid.testInstrumentationRunnerArguments.class=app.dadsaga.presentation.film.SagaFilmMeasurementTests`
 * (`…analyzer=none` for the same film with no face looked for), then `adb logcat -d -s SagaFilmMeasure`. With
 * `-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true` the film stays in the test package's cache, to be
 * copied with `adb exec-out run-as app.dadsaga.presentation.test cat cache/SagaFilms/<folder>/DadSaga-Nikos.mp4`.
 */
@RunWith(AndroidJUnit4::class)
class SagaFilmMeasurementTests {
    @Test
    fun givenASampleFamilysWholeFilm_whenMadeOnThisDevice_thenItsTimeMemoryHeatAndFramesAreLogged() =
        runBlocking<Unit> {
            val arguments = InstrumentationRegistry.getArguments()
            assumeTrue(arguments.getString("measure") == "true")
            val looks = arguments.getString("analyzer") != "none"
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val inGreek = FilmTestMedia.inLanguage(context, "el")
            val photos = photos()
            val tone = FilmTestMedia.tone(File(context.cacheDir, "measured.wav"), MUSIC_SECONDS)
            val subjects = TimedSubjects(looks)
            val renderer =
                SagaFilmRenderer(inGreek, GetPhotoUseCase { id, _ -> photos[id] }, subjects, { MusicSource.of(tone) })
            val script = script()
            val power = context.getSystemService(PowerManager::class.java)
            var running = true
            var peakPss = 0
            var peakBoth = 0L
            var warmest = power.currentThermalStatus
            val sampler =
                thread(name = "film-measure") {
                    while (running) {
                        val memory = Debug.MemoryInfo().also(Debug::getMemoryInfo)
                        peakPss = maxOf(peakPss, memory.totalPss)
                        peakBoth = maxOf(peakBoth, memory.totalPss + dmabufKilobytes())
                        warmest = maxOf(warmest, power.currentThermalStatus)
                        SystemClock.sleep(SAMPLE_MS)
                    }
                }
            // An earlier run's film stays otherwise: the test package is kept installed.
            renderer.discardLeftoverFilms()
            val start = SystemClock.elapsedRealtime()
            val file = renderer.render(script) {}
            val seconds = (SystemClock.elapsedRealtime() - start) / 1000.0
            running = false
            sampler.join()
            val expected = script.scenes.sumOf { SagaFilmTiming.frames(it.seconds, 30) }
            Log.i(
                TAG,
                "analyzer=$looks frames=$expected written=${videoSamples(file)} filmSeconds=${expected / 30.0} " +
                    "madeIn=${"%.1f".format(seconds)}s peakPssMB=${peakPss / 1024} " +
                    "peakPssPlusDmabufMB=${peakBoth / 1024} warmestThermal=$warmest " +
                    "lookingSeconds=${"%.1f".format(
                        subjects.looking.get() / 1000.0,
                    )} subjectsFound=${subjects.found.get()} " +
                    "fileMB=${file.length() / 1_048_576} file=${file.path}",
            )
            tone.delete()
        }

    /** The phone's own analyzer, timed; or none, when [looks] is false. */
    private class TimedSubjects(
        private val looks: Boolean,
    ) : FindPhotoSubjectUseCase {
        private val analyzer = DefaultFindPhotoSubjectUseCase(FaceDetectorPhotoAnalyzer())
        val looking = AtomicLong()
        val found = AtomicLong()

        override suspend fun execute(photo: ByteArray): PhotoFraming? {
            if (!looks) return null
            val start = SystemClock.elapsedRealtime()
            return analyzer.execute(photo).also {
                looking.addAndGet(SystemClock.elapsedRealtime() - start)
                if (it != null) found.incrementAndGet()
            }
        }
    }

    /** Ten photos with faces, eleven without, upright and turned, 2048 px on their longer side. */
    private fun photos(): Map<String, ByteArray> =
        (0 until PHOTOS).associate { index ->
            val tall = index % 3 != 0
            val (width, height) = if (tall) 1536 to 2048 else 2048 to 1536
            val color = Color.HSVToColor(floatArrayOf(index * 360f / PHOTOS, 0.35f, 0.85f))
            "p$index" to
                FilmTestMedia.photo(
                    width,
                    height,
                    color,
                    faces =
                        if (index % 2 == 0 &&
                            index < 20
                        ) {
                            1 + index % 3
                        } else {
                            0
                        },
                )
        }

    /** The sample family's first year: the scenes a storyboard of it would have, with their seconds. */
    private fun script(): SagaFilmScript {
        var photo = 0

        fun next() = "p${photo++}"
        val scenes = mutableListOf(SagaFilmScene(4.0, SampleFilm.opening), SagaFilmScene(3.0, SampleFilm.chapter))
        repeat(FIRSTS_WITH_PHOTOS) {
            scenes += SagaFilmScene(4.0, SampleFilm.first(next()))
            if (it % 2 == 0) scenes += SagaFilmScene(2.5, SagaFilmCard.Photo(next()))
        }
        repeat(2) { scenes += SagaFilmScene(4.0, SampleFilm.first(null)) }
        scenes += SagaFilmScene(3.0, SampleFilm.chapter)
        repeat(2) { scenes += SagaFilmScene(4.0, SampleFilm.boss(next())) }
        while (photo < PHOTOS) scenes += SagaFilmScene(2.5, SagaFilmCard.Photo(next()))
        scenes += SagaFilmScene(6.0, SampleFilm.credits)
        return SampleFilm.script(scenes)
    }

    private fun videoSamples(file: File): Int {
        val extractor = MediaExtractor()
        extractor.setDataSource(file.path)
        return try {
            val track =
                (0 until extractor.trackCount).first {
                    extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/")
                }
            extractor.selectTrack(track)
            var count = 0
            while (extractor.sampleTrackIndex >= 0) {
                count++
                extractor.advance()
            }
            count
        } finally {
            extractor.release()
        }
    }

    /** The dma-bufs this process holds, from its own fdinfo, each counted once: `:filmkit`'s measurement's. */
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
        const val TAG = "SagaFilmMeasure"
        const val SAMPLE_MS = 500L
        const val MUSIC_SECONDS = 132.0
        const val PHOTOS = 21
        const val FIRSTS_WITH_PHOTOS = 8
    }
}
