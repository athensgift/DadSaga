package app.dadsaga.presentation.film

import android.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.FindPhotoSubjectUseCase
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.filmkit.FilmEncoder
import app.dadsaga.filmkit.MusicSource
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.presentation.film.rendering.SagaFilmRenderer
import app.dadsaga.presentation.film.view.SagaFilmPlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The made film played by the platform's `MediaPlayer` on a `TextureView` (ADR-0123 §3): a real film the renderer
 * writes, at a third of the size, plays at once, its position rises, Pause and Play take turns; a file that isn't a
 * film says it can't be played here.
 */
@RunWith(AndroidJUnit4::class)
class SagaFilmPlayerDeviceTests {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val directory = File(context.cacheDir, "PlayerTestFilms")
    private val tone = FilmTestMedia.tone(File(context.cacheDir, "player-tone.wav"), SECONDS * 2)
    private val photo = FilmTestMedia.photo(1152, 2048, Color.rgb(170, 200, 235))
    private val actions = RecordingFilmActions()

    private fun LocalizedText.string(): String = resolve(FilmTestMedia.inLanguage(context, "en").resources)

    @After
    fun tidy() {
        directory.deleteRecursively()
        tone.delete()
    }

    private fun film(): File =
        runBlocking(Dispatchers.Main) {
            SagaFilmRenderer(
                FilmTestMedia.inLanguage(context, "en"),
                GetPhotoUseCase { id, _ -> photo.takeIf { id == "photo" } },
                FindPhotoSubjectUseCase { null },
                { MusicSource.of(tone) },
                directory,
                pixelScale = 1.0 / 3,
                progressDispatcher = Dispatchers.Main,
                encode = { timeline, file, progress -> FilmEncoder().encode(timeline, file, progress) },
            ).render(
                SampleFilm.script(
                    listOf(
                        SagaFilmScene(SECONDS, SampleFilm.first("photo")),
                        SagaFilmScene(SECONDS, SampleFilm.credits),
                    ),
                ),
            ) {}
        }

    private fun show(file: File) {
        val made =
            SagaFilmMade(
                file = file,
                title = "Νίκος – DadSaga",
                format = SagaFilmFormat.VERTICAL,
                shareTitle = Strings.shareTheFilm,
                saveTitle = Strings.saveToGallery,
                note = Strings.filmKeepingNote,
                anotherTitle = Strings.makeAnother,
                save = SagaFilmSave.Idle,
            )
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) { SagaFilmPlayerView(made, actions) }
        }
    }

    private fun position(): String? =
        rule
            .onNode(positionSlider())
            .fetchSemanticsNode()
            .config
            .getOrElseNullable(SemanticsProperties.StateDescription) { null }

    private fun positionSlider() =
        SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(Strings.filmPosition.string()))

    @Test
    fun givenAMadeFilm_whenShown_thenItPlaysAtOnceAndPauseAndPlayTakeTurns() {
        show(film())
        // It plays at once: the button offers Pause, and the position moves on.
        rule.waitUntil(TIMEOUT) { has(Strings.pauseTheFilm.string()) }
        val first = position()
        rule.waitUntil(TIMEOUT) { position() != first }
        rule.onNodeWithContentDescription(Strings.pauseTheFilm.string()).performClick()
        rule.waitUntil(TIMEOUT) { has(Strings.playTheFilm.string()) }
        // Paused, it stays where it is.
        val paused = position()
        Thread.sleep(PAUSE_CHECK)
        rule.waitForIdle()
        assertEquals(paused, position())
        rule.onNodeWithContentDescription(Strings.playTheFilm.string()).performClick()
        rule.waitUntil(TIMEOUT) { has(Strings.pauseTheFilm.string()) }
    }

    @Test
    fun givenAFileThatIsntAFilm_whenShown_thenItSaysItCantBePlayedAndSharingStays() {
        directory.mkdirs()
        val broken = File(directory, "broken.mp4").apply { writeText("not a film") }
        show(broken)
        rule.waitUntil(TIMEOUT) {
            rule.onAllNodes(hasText(Strings.filmCantPlay.string())).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText(Strings.shareTheFilm.string()).performClick()
        assertEquals(listOf("share Νίκος – DadSaga"), actions.calls)
    }

    private fun has(description: String): Boolean =
        rule.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()

    private companion object {
        const val SECONDS = 2.0
        const val TIMEOUT = 15_000L
        const val PAUSE_CHECK = 500L
    }
}
