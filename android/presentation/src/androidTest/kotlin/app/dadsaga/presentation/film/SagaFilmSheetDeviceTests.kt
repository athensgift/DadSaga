package app.dadsaga.presentation.film

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.presentation.R
import app.dadsaga.presentation.film.view.SagaFilmActions
import app.dadsaga.presentation.film.view.SagaFilmSheet
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/**
 * The film sheet's body in each state (ADR-0037 §4, ADR-0123 §2), drawn from plain states with a recorder for the
 * actions: what shows, what each tap asks for, TalkBack's selected tiles, Greek, and the largest font.
 */
@RunWith(AndroidJUnit4::class)
class SagaFilmSheetDeviceTests {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val actions = RecordingFilmActions()
    private val anna = UUID.randomUUID()
    private val niko = UUID.randomUUID()

    private fun LocalizedText.string(language: String = "en"): String =
        resolve(FilmTestMedia.inLanguage(context, language).resources)

    private fun show(
        state: SagaFilmViewState,
        language: String = "en",
        fontScale: Float = 1f,
    ) {
        rule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.Locales(LocaleList(language)) then
                    DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                DadSagaTheme(darkTheme = false, increasedContrast = false) {
                    SagaFilmSheet(state, actions, reduceMotion = { true })
                }
            }
        }
        rule.waitForIdle()
    }

    private fun setup(
        notice: LocalizedText? = null,
        empty: Boolean = false,
        children: Boolean = true,
    ) = SagaFilmSetup(
        childLabel = Strings.child,
        periodLabel = Strings.period,
        formatLabel = Strings.format,
        note = Strings.filmKeepingNote,
        children =
            if (children) {
                listOf(
                    SagaFilmChildChoice(anna, "Άννα"),
                    SagaFilmChildChoice(niko, "Νίκος"),
                )
            } else {
                emptyList()
            },
        selectedChildID = anna,
        periods =
            listOf(
                SagaFilmPeriodChoice("year-1", Strings.year(1)),
                SagaFilmPeriodChoice("everything", Strings.theWholeSaga),
            ),
        selectedPeriodID = "year-1",
        formats =
            listOf(
                SagaFilmFormatChoice(SagaFilmFormat.VERTICAL, Strings.vertical, R.drawable.symbol_crop_portrait),
                SagaFilmFormatChoice(SagaFilmFormat.WIDE, Strings.wide, R.drawable.symbol_crop_landscape),
            ),
        selectedFormat = SagaFilmFormat.VERTICAL,
        music =
            SagaFilmMusicSetup(
                label = Strings.music,
                choices =
                    listOf(
                        SagaFilmMusicChoice("theme", LocalizedText.Verbatim("Theme"), LocalizedText.Verbatim("Gentle")),
                        SagaFilmMusicChoice(
                            "lullaby",
                            LocalizedText.Verbatim("Lullaby"),
                            LocalizedText.Verbatim("Calm"),
                        ),
                    ),
                selectedID = "theme",
                isPlaying = false,
                actionTitle = Strings.listenToTheMusic,
            ),
        datesLabel = Strings.datesInTheFilm,
        datesNote = Strings.datesInFilmExplainer,
        showsDates = true,
        notice = notice,
        makeTitle =
            when {
                empty -> null
                notice == null -> Strings.makeTheFilm
                else -> Strings.makeItAgain
            },
        emptyMessage = if (empty) Strings.filmEmpty else null,
    )

    @Test
    fun givenTheFilmCantBeRead_whenTryAgainIsTapped_thenItLoadsAgain() {
        show(SagaFilmViewState.Unavailable(SagaFilmNotice(Strings.theFilmCantBeMade, Strings.tryAgain)))
        rule.onNodeWithText(Strings.theFilmCantBeMade.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.tryAgain.string()).performClick()
        assertEquals(listOf("reload"), actions.calls)
    }

    @Test
    fun givenTheChoices_whenEachIsTapped_thenEachIsAskedFor() {
        show(SagaFilmViewState.Ready(setup()))
        rule.onNodeWithText("Άννα").assertIsSelected()
        rule.onNodeWithText("Νίκος").assertIsNotSelected().performClick()
        rule.onNodeWithText(Strings.vertical.string()).assertIsSelected()
        rule.onNodeWithText(Strings.wide.string()).performClick()
        rule.onNodeWithContentDescription(Strings.listenToTheMusic.string()).performScrollTo().performClick()
        rule.onNodeWithText(Strings.datesInTheFilm.string(), substring = true).performScrollTo().performClick()
        rule.onNodeWithText(Strings.makeTheFilm.string()).performScrollTo().performClick()
        assertEquals(
            listOf("child $niko", "format WIDE", "listen", "dates false", "make true"),
            actions.calls,
        )
    }

    @Test
    fun givenThePeriodMenu_whenAnotherPeriodIsChosen_thenItIsAskedFor() {
        show(SagaFilmViewState.Ready(setup()))
        rule
            .onNode(dropdownNamed(Strings.period.string()))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, Strings.year(1).string()))
            .performClick()
        rule.onNodeWithText(Strings.theWholeSaga.string()).performClick()
        assertEquals(listOf("period everything"), actions.calls)
    }

    @Test
    fun givenAFilmThatStopped_whenShown_thenTheNoticeAndMakeItAgainShow() {
        show(SagaFilmViewState.Ready(setup(notice = Strings.filmInterrupted)))
        rule.onNodeWithText(Strings.filmInterrupted.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.makeItAgain.string()).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun givenAPeriodWithNothingInIt_whenShown_thenTheCalmLineShowsAndNoButton() {
        show(SagaFilmViewState.Ready(setup(empty = true)))
        rule.onNodeWithText(Strings.filmEmpty.string()).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(Strings.makeTheFilm.string()).assertDoesNotExist()
    }

    @Test
    fun givenAFilmBeingMade_whenShown_thenItsProgressShowsAndCancelStopsIt() {
        show(
            SagaFilmViewState.Making(
                SagaFilmMaking(Strings.makingYourFilm, 0.6, Strings.keepOpenWhileFilmMade, Strings.cancel),
            ),
        )
        rule
            .onNode(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ContentDescription,
                    listOf(Strings.makingYourFilm.string()),
                ),
            ).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "60%"))
        rule.onNodeWithText(Strings.cancel.string()).performClick()
        assertEquals(listOf("cancel"), actions.calls)
    }

    @Test
    fun givenAMadeFilmThatCantPlay_whenShown_thenSharingAndSavingStillWork() {
        show(SagaFilmViewState.Made(made(File(context.cacheDir, "missing.mp4"))))
        rule.waitUntil(TIMEOUT) {
            rule.onAllNodesWithTextCount(Strings.filmCantPlay.string()) == 1
        }
        rule.onNodeWithText(Strings.shareTheFilm.string()).performScrollTo().performClick()
        rule.onNodeWithText(Strings.saveToGallery.string()).performScrollTo().performClick()
        rule.onNodeWithText(Strings.makeAnother.string()).performScrollTo().performClick()
        assertEquals(listOf("share Άννα – DadSaga", "save", "another"), actions.calls)
    }

    @Test
    fun givenAFilmSaved_whenShown_thenSaveWaitsAndTheLineSaysSo() {
        show(SagaFilmViewState.Made(made(File(context.cacheDir, "missing.mp4"), SagaFilmSave.Saved(Strings.filmSaved))))
        rule.onNodeWithText(Strings.filmSaved.string()).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(Strings.saveToGallery.string()).performScrollTo().performClick()
        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun givenGreek_whenTheChoicesShow_thenTheyAreInGreek() {
        show(SagaFilmViewState.Ready(setup()), language = "el")
        rule.onNodeWithText(Strings.makeTheFilm.string("el")).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(Strings.filmKeepingNote.string("el")).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun givenTheLargestFont_whenTheChoicesShow_thenEveryChoiceIsWhole() {
        show(SagaFilmViewState.Ready(setup()), language = "el", fontScale = 2f)
        listOf("Άννα", "Νίκος", Strings.vertical.string("el"), Strings.wide.string("el")).forEach {
            rule.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
        rule.onNodeWithText(Strings.makeTheFilm.string("el")).performScrollTo().assertIsDisplayed()
    }

    private fun made(
        file: File,
        save: SagaFilmSave = SagaFilmSave.Idle,
    ) = SagaFilmMade(
        file = file,
        title = "Άννα – DadSaga",
        format = SagaFilmFormat.VERTICAL,
        shareTitle = Strings.shareTheFilm,
        saveTitle = Strings.saveToGallery,
        note = Strings.filmKeepingNote,
        anotherTitle = Strings.makeAnother,
        save = save,
    )

    private fun dropdownNamed(name: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(name)) and
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)

    private fun ComposeContentTestRule.onAllNodesWithTextCount(text: String): Int =
        onAllNodes(hasText(text)).fetchSemanticsNodes().size

    private companion object {
        const val TIMEOUT = 5_000L
    }
}

/** What the sheet asked for, in order. */
internal class RecordingFilmActions : SagaFilmActions {
    val calls = mutableListOf<String>()

    override fun close() {
        calls += "close"
    }

    override fun reload() {
        calls += "reload"
    }

    override fun selectChild(id: UUID) {
        calls += "child $id"
    }

    override fun selectPeriod(id: String) {
        calls += "period $id"
    }

    override fun selectFormat(format: SagaFilmFormat) {
        calls += "format $format"
    }

    override fun selectMusic(id: String) {
        calls += "music $id"
    }

    override fun listenToMusic() {
        calls += "listen"
    }

    override fun stopMusic() {
        calls += "stop"
    }

    override fun setShowsDates(showsDates: Boolean) {
        calls += "dates $showsDates"
    }

    override fun makeFilm(reduceMotion: Boolean) {
        calls += "make $reduceMotion"
    }

    override fun cancel() {
        calls += "cancel"
    }

    override fun makeAnother() {
        calls += "another"
    }

    override fun saveToGallery() {
        calls += "save"
    }

    override fun share(made: SagaFilmMade) {
        calls += "share ${made.title}"
    }
}
