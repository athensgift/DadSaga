package app.dadsaga.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.runComposition
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.AppLink
import app.dadsaga.application.GetWeeklyHighlightsUseCase
import app.dadsaga.application.WeeklyHighlights
import app.dadsaga.domain.CapturedMoment
import app.dadsaga.domain.Child
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.Locale
import java.util.UUID

/**
 * The widget composed by Glance and inflated as a launcher does (ADR-0114 §11): each content in each size, in both
 * languages, the stored choice, and a running session that follows a refresh. A choice saved within a session is
 * checked by hand: `runComposition` takes one state. Run by hand on the emulator
 * (`./gradlew :widget:connectedDebugAndroidTest`); `check` compiles it.
 */
@OptIn(ExperimentalGlanceApi::class)
@RunWith(AndroidJUnit4::class)
class HomeGlanceWidgetDeviceTests {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val nikos = Child(name = "Νίκος", birthDay = null)
    private val lena = Child(name = "Λένα", birthDay = null)
    private val refreshes = MutableStateFlow(0L)
    private val retries = mutableListOf<Instant?>()

    /** What is stored, as the tests change it. */
    private var isDone = false
    private var photo: ByteArray? = null
    private var hasFamily = true
    private var fails = false

    private val highlights =
        object : GetWeeklyHighlightsUseCase {
            override suspend fun execute(
                childID: UUID?,
                date: Instant,
                photoMaxPixelSize: Int?,
            ): WeeklyHighlights? {
                check(!fails) { "The store doesn't open." }
                if (!hasFamily) return null
                return WeeklyHighlights(
                    child = if (childID == lena.id) lena else nikos,
                    childCount = 2,
                    quest = WeeklyHighlights.QuestSlot.Suggested(quest, isDone),
                    latestMoment = moment,
                    momentPhoto = photo.takeIf { photoMaxPixelSize != null },
                    validUntil = Instant.MAX,
                )
            }
        }

    private val quest =
        Quest(
            id = "q1",
            worldID = "w1",
            title = LocalizedText(el = "Ώρα αγκαλιάς", en = "Cuddle time"),
            description = LocalizedText(el = "x", en = "x"),
            skill = Skill.CARE,
            xp = 15,
            minAgeMonths = 0,
        )
    private val moment =
        CapturedMoment(
            eventID = UUID.randomUUID(),
            authorID = UUID.randomUUID(),
            first = FirstMoment("f1", 1, "👣", LocalizedText(el = "Πρώτα βήματα", en = "First steps"), 30, null),
            date = Instant.parse("2026-05-28T12:00:00Z"),
            note = null,
            photoIDs = emptyList(),
        )

    private val widget =
        HomeGlanceWidget {
            WidgetDependencies(
                HomeWidgetSource(highlights, HomeWidgetPresenter()),
                refreshes,
                intent = { context, link: AppLink? -> Intent(Intent.ACTION_VIEW).setPackage(context.packageName) },
                onLoaded = retries::add,
            )
        }

    private fun inLanguage(language: String): Context =
        context.createConfigurationContext(
            Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) },
        )

    private fun drawn(
        size: DpSize,
        language: String = "en",
    ): View =
        runBlocking {
            inflate(widget.compose(inLanguage(language), size = size, state = mutablePreferencesOf()))
        }

    private fun inflate(views: RemoteViews): View {
        lateinit var root: View
        instrumentation.runOnMainSync { root = views.apply(context, FrameLayout(context)) }
        return root
    }

    private fun View.all(): List<View> =
        listOf(this) + if (this is ViewGroup) (0 until childCount).flatMap { getChildAt(it).all() } else emptyList()

    /** Without the thin space before a tonos. */
    private fun View.texts() = all().filterIsInstance<TextView>().map { it.text.toString().trim() }

    private fun View.photos() =
        all().filterIsInstance<ImageView>().filter {
            it.scaleType ==
                ImageView.ScaleType.CENTER_CROP
        }

    private fun jpeg(): ByteArray =
        ByteArrayOutputStream()
            .also {
                Bitmap
                    .createBitmap(40, 30, Bitmap.Config.ARGB_8888)
                    .apply { eraseColor(Color.RED) }
                    .compress(Bitmap.CompressFormat.JPEG, 90, it)
            }.toByteArray()

    @Test
    fun givenTheSmallSize_whenDrawn_thenOnlyTheQuestShowsInEachLanguage() {
        photo = jpeg()

        val english = drawn(HomeGlanceWidget.SMALL)
        assertEquals(listOf("Quest of the week", "Νίκος", "Cuddle time", "Care"), english.texts())
        assertTrue(english.photos().isEmpty())

        assertTrue("Ώρα αγκαλιάς" in drawn(HomeGlanceWidget.SMALL, "el").texts())
    }

    @Test
    fun givenTheMediumSize_whenDrawn_thenTheMomentStandsBesideTheQuest() {
        val plain = drawn(HomeGlanceWidget.MEDIUM)
        assertTrue(plain.texts().containsAll(listOf("Cuddle time", "👣", "First steps")))
        assertTrue(plain.photos().isEmpty())

        photo = jpeg()
        val withPhoto = drawn(HomeGlanceWidget.MEDIUM, "el")
        assertTrue(withPhoto.texts().containsAll(listOf("Ώρα αγκαλιάς", "👣 Πρώτα βήματα")))
        assertEquals(1, withPhoto.photos().size)
    }

    @Test
    fun givenAPhotoThatCantBeRead_whenDrawn_thenTheTileIsTheOneWithout() {
        photo = byteArrayOf(1, 2, 3)

        val drawn = drawn(HomeGlanceWidget.MEDIUM)

        assertTrue(drawn.photos().isEmpty())
        assertTrue("First steps" in drawn.texts())
    }

    @Test
    fun givenNoFamilyOrAFailedRead_whenDrawn_thenTheMessageShowsAndOnlyTheFailureIsTriedAgain() {
        hasFamily = false
        for (size in listOf(HomeGlanceWidget.SMALL, HomeGlanceWidget.MEDIUM)) {
            assertEquals(1, drawn(size).texts().size)
        }
        assertEquals(setOf(null), retries.toSet())

        fails = true
        assertEquals(1, drawn(HomeGlanceWidget.SMALL).texts().size)
        assertTrue(retries.last() != null)
    }

    @Test
    fun givenARunningSession_whenTheQuestIsDoneAndUndone_thenEachRefreshIsDrawn() =
        runBlocking {
            withTimeout(TIMEOUT_MILLIS) {
                val session =
                    widget.runComposition(
                        inLanguage("en"),
                        sizes = listOf(HomeGlanceWidget.SMALL),
                        state = mutablePreferencesOf(),
                    )
                val seen = mutableListOf<Boolean>()
                session.first { views ->
                    val done = inflate(views).texts().any { it.startsWith("✓") }
                    if (seen.lastOrNull() != done) {
                        seen += done
                        isDone = !done
                        refreshes.value += 1
                    }
                    seen.size == 3
                }
                assertEquals(listOf(false, true, false), seen)
            }
        }

    @Test
    fun givenBothSizesInASession_whenRefreshed_thenItIsReadOnce() =
        runBlocking {
            withTimeout(TIMEOUT_MILLIS) {
                val sizes = listOf(HomeGlanceWidget.SMALL, HomeGlanceWidget.MEDIUM)
                widget.runComposition(inLanguage("en"), sizes = sizes, state = mutablePreferencesOf()).first { views ->
                    val isDrawnDone = inflate(views).texts().any { it.startsWith("✓") }
                    if (!isDone) {
                        isDone = true
                        refreshes.value += 1
                    }
                    // The session still runs: time for the other size to read too, if it would.
                    if (isDrawnDone) delay(SECOND_READ_MILLIS)
                    isDrawnDone
                }
            }
            assertEquals(2, retries.size)
        }

    @Test
    fun givenATitleStartingWithATonos_whenDrawn_thenNothingIsLeftOfItsLine() {
        val paint = Paint().apply { textSize = 100f }
        for (typeface in listOf(Typeface.DEFAULT, Typeface.DEFAULT_BOLD)) {
            paint.typeface = typeface
            for (capital in TONOS_CAPITALS) {
                val text = "$capital".withRoomForItsTonos()
                val bounds = Rect()
                paint.getTextBounds(text, 0, text.length, bounds)
                assertTrue("$capital starts at ${bounds.left}", bounds.left >= 0)
            }
        }
    }

    @Test
    fun givenAChoiceInTheState_whenDrawn_thenTheChosenChildShowsWithoutThePhoto() =
        runBlocking {
            photo = jpeg()
            val state = mutablePreferencesOf().also { WidgetChoice(lena.id, showsPhoto = false).writeTo(it) }
            withTimeout(TIMEOUT_MILLIS) {
                val views =
                    widget
                        .runComposition(inLanguage("en"), sizes = listOf(HomeGlanceWidget.MEDIUM), state = state)
                        .first { "Λένα" in inflate(it).texts() }
                assertFalse("Νίκος" in inflate(views).texts())
                assertTrue(inflate(views).photos().isEmpty())
            }
        }

    private companion object {
        const val TIMEOUT_MILLIS = 20_000L
        const val SECOND_READ_MILLIS = 1_000L
    }
}
