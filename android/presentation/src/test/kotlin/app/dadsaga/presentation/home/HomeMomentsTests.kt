package app.dadsaga.presentation.home

import app.dadsaga.domain.ProgressEvent
import app.dadsaga.heroart.ChildTrait
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset

/** Home's legendary moments and the traits they give, iOS's `HomeMomentsTests`, the parts 2.6a shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeMomentsTests {
    private val todayDate: LocalDate = HomeStub.today.atZone(ZoneOffset.UTC).toLocalDate()

    @Test
    fun `given no moments, when home loads, then the section is empty, with no count and the prompt`() =
        runTest {
            val moments = home(HomeStores(HomeStub.profile).overview()).loaded.moments

            assertEquals(Moments(count = 0, cards = emptyList(), emptyText = Strings.firstsEmpty), moments)
        }

    @Test
    fun `given two moments, one with a note, when home loads, then newest first, the noted one with its note`() =
        runTest {
            val older =
                HomeStub.entry(
                    ProgressEvent.Kind.First("f1"),
                    date = HomeStub.today.minus(Duration.ofDays(1)),
                    note = "στο σαλόνι",
                )
            val newer = HomeStub.entry(ProgressEvent.Kind.First("f2"))

            val moments = home(HomeStores(HomeStub.profile, events = listOf(older, newer)).overview()).loaded.moments

            assertEquals(2, moments.count)
            assertEquals(listOf(newer.id, older.id), moments.cards.map { it.id })
            // Without a note the day stands alone: no trailing dot.
            assertEquals(LocalizedText.Joined(listOf(LocalizedText.Day(todayDate))), moments.cards[0].subtitle)
            assertEquals(
                LocalizedText.Joined(
                    listOf(LocalizedText.Day(todayDate.minusDays(1)), LocalizedText.Verbatim("στο σαλόνι")),
                ),
                moments.cards[1].subtitle,
            )
        }

    @Test
    fun `given siblings, when one captured her firsts, then only she has their traits, and crawl draws nothing`() =
        runTest {
            val events =
                listOf(
                    HomeStub.entry(ProgressEvent.Kind.First("f1"), child = HomeStub.niko),
                    HomeStub.entry(ProgressEvent.Kind.First("f2"), child = HomeStub.niko),
                )

            val companions = home(HomeStores(HomeStub.family, events = events).overview()).loaded.companions

            assertEquals(setOf(ChildTrait.WALKS), companions.first { it.id == HomeStub.niko.id }.traits)
            assertTrue(companions.first { it.id == HomeStub.eleni.id }.traits.isEmpty())
        }

    @Test
    fun `given a moment with photos, when home loads, then its card has them all, the cover first, and their count`() =
        runTest {
            val withPhotos = HomeStub.entry(ProgressEvent.Kind.First("f1")).copy(photoIDs = listOf("a", "b"))
            val without =
                HomeStub.entry(
                    ProgressEvent.Kind.First("f2"),
                    date = HomeStub.today.minus(Duration.ofDays(1)),
                )

            val cards =
                home(
                    HomeStores(HomeStub.profile, events = listOf(withPhotos, without)).overview(),
                ).loaded.moments.cards

            assertEquals(listOf("a", "b"), cards[0].photoIDs)
            assertEquals(Strings.photosCount(2), cards[0].photoCount)
            assertEquals(emptyList<String>(), cards[1].photoIDs)
            assertNull(cards[1].photoCount)
        }

    @Test
    fun `given every first offered is captured, when home loads, then no first can be captured, with no remark`() =
        runTest {
            val one = listOf(HomeStub.entry(ProgressEvent.Kind.First("f1")))
            val both = one + HomeStub.entry(ProgressEvent.Kind.First("f2"))

            assertTrue(home(HomeStores(HomeStub.profile, events = one).overview()).loaded.moments.canCapture)
            val moments = home(HomeStores(HomeStub.profile, events = both).overview()).loaded.moments
            assertFalse(moments.canCapture)
            assertEquals(2, moments.count)
        }
}
