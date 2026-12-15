package app.dadsaga.presentation.settings

import app.dadsaga.application.SavePreferencesUseCase
import app.dadsaga.application.StartOverUseCase
import app.dadsaga.application.StubError
import app.dadsaga.domain.Appearance
import app.dadsaga.domain.Preferences
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.onboarding.childScope
import app.dadsaga.presentation.shared.AppearanceChoice
import app.dadsaga.presentation.shared.PreferencesChoice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

/**
 * Settings' own rows (ADR-0109 §3, §5, §6, §7): iOS's `SettingsViewModelTests` for the preferences, the contact and
 * Start over, without the hero's cases (Android's list draws no hero) and with the language's, which Android sets in
 * the app.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsPreferencesTests {
    private val rootPreferences = MutableStateFlow(PreferencesChoice())
    private val rootTold = mutableListOf<PreferencesChoice>()
    private var startedOver = 0
    private var imported = 0
    private val saved = mutableListOf<Preferences>()
    private val saveGates = ArrayDeque<CompletableDeferred<Unit>>()
    private var saveFails = false
    private var erases = 0
    private var eraseFails = false
    private var eraseGate: CompletableDeferred<Unit>? = null
    private val language = FakeLanguage()

    private val save =
        SavePreferencesUseCase { preferences ->
            saveGates.removeFirstOrNull()?.await()
            if (saveFails) throw StubError()
            saved += preferences
        }

    private val startOver =
        StartOverUseCase { _ ->
            erases += 1
            eraseGate?.await()
            if (eraseFails) throw StubError()
        }

    private val root =
        SettingsRoot(
            preferences = rootPreferences,
            onPreferencesChanged = {
                rootTold += it
                rootPreferences.value = it
            },
            onStartedOver = { startedOver += 1 },
            onSagaImported = { imported += 1 },
            onWorking = {},
        )

    private fun TestScope.settings(
        info: AppInfo = configured,
        shown: MutableStateFlow<Boolean> = MutableStateFlow(true),
    ): SettingsViewModel =
        SettingsViewModel(
            SettingsPages(
                { error("No page here.") },
                { error("No page here.") },
                { _, _ -> error("No page here.") },
                { _, _, _ -> error("No page here.") },
                { error("No page here.") },
            ),
            shown,
            root,
            SettingsUseCases(save, startOver),
            language,
            info,
            now = { NOW },
            scope = childScope(),
        ).also { runCurrent() }

    @Test
    fun `given Automatic and haptics on, when choosing Dark and haptics off, then both are stored, the root told`() =
        runTest {
            val sut = settings()

            sut.setAppearance(AppearanceChoice.DARK)
            sut.setHapticsEnabled(false)
            runCurrent()

            val expected = PreferencesChoice(AppearanceChoice.DARK, isHapticsEnabled = false)
            assertEquals(expected, sut.preferences.value)
            assertEquals(expected, rootTold.last())
            assertEquals(Preferences(Appearance.DARK, hapticsEnabled = false), saved.last())
        }

    @Test
    fun `given Dark with haptics off at the root, when Settings opens, then it shows them without reading storage`() =
        runTest {
            rootPreferences.value = PreferencesChoice(AppearanceChoice.DARK, isHapticsEnabled = false)

            val sut = settings()

            assertEquals(PreferencesChoice(AppearanceChoice.DARK, isHapticsEnabled = false), sut.preferences.value)
            assertTrue(saved.isEmpty())
        }

    @Test
    fun `given Automatic, when choosing Automatic again, then nothing is stored and the root is not told`() =
        runTest {
            val sut = settings()

            sut.setAppearance(AppearanceChoice.SYSTEM)
            runCurrent()

            assertTrue(saved.isEmpty())
            assertTrue(rootTold.isEmpty())
        }

    @Test
    fun `given a slow first save, when changing appearance then haptics, then the store ends with both changes`() =
        runTest {
            val slow = CompletableDeferred<Unit>()
            saveGates += slow
            val sut = settings()

            sut.setAppearance(AppearanceChoice.LIGHT)
            runCurrent()
            sut.setHapticsEnabled(false)
            runCurrent()
            slow.complete(Unit)
            runCurrent()

            assertEquals(
                listOf(
                    Preferences(Appearance.LIGHT, hapticsEnabled = true),
                    Preferences(Appearance.LIGHT, hapticsEnabled = false),
                ),
                saved,
            )
        }

    @Test
    fun `given saving fails, when choosing Light, then the screen keeps Light and says nothing`() =
        runTest {
            saveFails = true
            val sut = settings()

            sut.setAppearance(AppearanceChoice.LIGHT)
            runCurrent()

            assertEquals(AppearanceChoice.LIGHT, sut.preferences.value.appearance)
            assertNull(sut.state.value.errorMessage)
        }

    @Test
    fun `given the dialog, when cancelling, then nothing is erased`() =
        runTest {
            val sut = settings()

            sut.askToStartOver()
            assertTrue(sut.state.value.isConfirmingStartOver)
            sut.cancelStartOver()
            runCurrent()

            assertFalse(sut.state.value.isConfirmingStartOver)
            assertEquals(0, erases)
            assertEquals(0, startedOver)
        }

    @Test
    fun `given two quick confirmations, when starting over, then the saga is erased once and onboarding opens once`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            eraseGate = gate
            val sut = settings()

            sut.askToStartOver()
            sut.startOver()
            sut.startOver()
            runCurrent()
            gate.complete(Unit)
            runCurrent()

            assertEquals(1, erases)
            assertEquals(1, startedOver)
            assertFalse(sut.state.value.isStartingOver)
        }

    @Test
    fun `given erasing fails, when starting over, then an error shows and the dad stays on Settings`() =
        runTest {
            eraseFails = true
            val sut = settings()

            sut.askToStartOver()
            sut.startOver()
            runCurrent()

            assertEquals(Strings.deleteFailedNothingChanged, sut.state.value.errorMessage)
            assertFalse(sut.state.value.isStartingOver)
            assertEquals(0, startedOver)

            sut.askToStartOver()
            assertNull(sut.state.value.errorMessage)
        }

    @Test
    fun `given a feedback address, when opening, then contact writes to it with the app's and Android's versions`() =
        runTest {
            val sut = settings()

            assertEquals(
                ContactMail("hello@dadsaga.app", "\n\n—\nDadSaga 0.1.0 (1) · Android 16"),
                sut.content.contact,
            )
        }

    @Test
    fun `given a version and a build, when opening, then About shows the version only`() =
        runTest {
            assertEquals("0.1.0", settings().content.version)
        }

    @Test
    fun `given the app's id, when opening, then rate and share use its Play listing`() =
        runTest {
            val listing = settings().content.playListing

            assertEquals("market://details?id=app.dadsaga", listing?.storeUri)
            assertEquals("https://play.google.com/store/apps/details?id=app.dadsaga", listing?.webUrl)
        }

    @Test
    fun `given no address, id or policy, when opening, then support and the policy row are hidden`() =
        runTest {
            val content = settings(AppInfo(version = "0.1.0", build = "1", androidRelease = "16")).content

            assertNull(content.contact)
            assertNull(content.playListing)
            assertNull(content.privacyPolicy)
        }

    @Test
    fun `given no email app took the contact, when the screen says so, then the address is offered to copy`() =
        runTest {
            val sut = settings()

            sut.mailFailed()

            assertEquals(
                MailFallback(Strings.noEmailApp(LocalizedText.Verbatim("hello@dadsaga.app")), "hello@dadsaga.app"),
                sut.state.value.mailFallback,
            )
            sut.closeMailFallback()
            assertNull(sut.state.value.mailFallback)
        }

    @Test
    fun `given no address, when the screen says no email app opened, then nothing opens`() =
        runTest {
            val sut = settings(AppInfo(version = "0.1.0", build = "1", androidRelease = "16"))

            sut.mailFailed()

            assertNull(sut.state.value.mailFallback)
        }

    @Test
    fun `given Greek set, when opening, then the language row says Greek`() =
        runTest {
            language.set = LanguageChoice.GREEK

            assertEquals(LanguageChoice.GREEK, settings().state.value.language)
        }

    @Test
    fun `given Automatic, when choosing English, then it shows at once and the system is told once`() =
        runTest {
            val sut = settings()

            sut.setLanguage(LanguageChoice.ENGLISH)
            sut.setLanguage(LanguageChoice.ENGLISH)

            assertEquals(LanguageChoice.ENGLISH, sut.state.value.language)
            assertEquals(listOf(LanguageChoice.ENGLISH), language.calls)
        }

    @Test
    fun `given another tab, when the system's page changed the language and Settings shows, then it reads it`() =
        runTest {
            val shown = MutableStateFlow(true)
            val sut = settings(shown = shown)
            shown.value = false
            runCurrent()

            language.set = LanguageChoice.GREEK
            shown.value = true
            runCurrent()

            assertEquals(LanguageChoice.GREEK, sut.state.value.language)
        }

    @Test
    fun `given Settings shown, when the language changed elsewhere and the screen starts again, then it reads it`() =
        runTest {
            val sut = settings()

            language.set = LanguageChoice.GREEK
            sut.screenStarted()

            assertEquals(LanguageChoice.GREEK, sut.state.value.language)
        }

    @Test
    fun `given a row behind the system's choice, when the dad picks what the row shows, then Android is told`() =
        runTest {
            val sut = settings()
            sut.setLanguage(LanguageChoice.GREEK)
            language.set = LanguageChoice.AUTOMATIC

            sut.setLanguage(LanguageChoice.GREEK)

            assertEquals(listOf(LanguageChoice.GREEK, LanguageChoice.GREEK), language.calls)
        }

    @Test
    fun `given the language Android has, when picked again, then nothing is asked of Android`() =
        runTest {
            language.set = LanguageChoice.ENGLISH
            val sut = settings()

            sut.setLanguage(LanguageChoice.ENGLISH)

            assertEquals(emptyList<LanguageChoice>(), language.calls)
        }

    private companion object {
        val NOW: Instant = Instant.ofEpochSecond(1_800_000_000)

        val configured =
            AppInfo(
                version = "0.1.0",
                build = "1",
                androidRelease = "16",
                feedbackAddress = "hello@dadsaga.app",
                privacyPolicy =
                    LocalizedText.Bilingual(
                        el = "https://dadsaga.app/el/privacy/",
                        en = "https://dadsaga.app/privacy/",
                    ),
                packageName = "app.dadsaga",
            )
    }
}

/** The app's language as the system keeps it: what is [set], and each change asked for. */
class FakeLanguage(
    var set: LanguageChoice = LanguageChoice.AUTOMATIC,
) : AppLanguage {
    val calls = mutableListOf<LanguageChoice>()

    override fun current(): LanguageChoice = set

    override fun set(choice: LanguageChoice) {
        calls += choice
        set = choice
    }
}
