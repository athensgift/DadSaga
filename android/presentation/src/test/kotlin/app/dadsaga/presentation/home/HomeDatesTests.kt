package app.dadsaga.presentation.home

import app.dadsaga.presentation.shared.EntryDateWindow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The date row on the quest and boss sheets (ADR-0147), iOS's `HomeViewModelTests+Dates`: today unless the dad picks
 * another day inside the days the card can be dated.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeDatesTests {
    private val stores = HomeStores(HomeStub.profile)
    private val recording = ControlledRecording(stores)
    private val today: LocalDate = HomeStub.today.atZone(ZoneOffset.UTC).toLocalDate()
    private val birth: LocalDate =
        HomeStub.niko.birthDay?.let { LocalDate.of(it.year, it.month, it.day) } ?: error("no birth")

    private val HomeViewModel.window: EntryDateWindow
        get() =
            when (val card = sheet?.card) {
                is QuestDetail -> card.dateWindow
                is BossDetail -> card.dateWindow
                else -> error("No quest or boss open")
            }

    @Test
    fun `given a card of after the birth, when its sheet opens, then it can be dated from the birth day to today`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)

            sut.selectCard("q1")
            assertEquals(EntryDateWindow(birth, today), sut.window)
            sut.dismissSheet()
            sut.selectCard("b1")

            assertEquals(EntryDateWindow(birth, today), sut.window)
        }

    @Test
    fun `given no day picked, when the quest is done, then it is recorded now`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)

            record(sut, "q1")

            assertEquals(listOf(HomeStub.today), recording.dates)
        }

    @Test
    fun `given a picked day, when the quest is done, then it is recorded on that day at this time of day`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.selectCard("q1")
            val picked = today.minusDays(5)

            sut.setCardDay(picked)
            sut.completeSelectedQuest()
            runCurrent()

            val stored =
                stores.progress
                    .fetchEvents()
                    .single()
                    .date
            assertEquals(picked, stored.atZone(ZoneOffset.UTC).toLocalDate())
            assertEquals(
                HomeStub.today.atZone(ZoneOffset.UTC).toLocalTime(),
                stored.atZone(ZoneOffset.UTC).toLocalTime(),
            )
        }

    @Test
    fun `given a picked day, when the boss is defeated, then it is recorded on that day`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.selectCard("b1")
            val picked = birth.plusDays(2)

            sut.setCardDay(picked)
            sut.defeatSelectedBoss()
            runCurrent()

            assertEquals(
                picked,
                stores.progress
                    .fetchEvents()
                    .single()
                    .date
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate(),
            )
        }

    @Test
    fun `given a day picked, when closing, then it asks, and picking today again is no change`() =
        runTest {
            val sut = home(stores.overview(), recording = recording)
            sut.selectCard("q1")

            sut.setCardDay(today.minusDays(1))
            sut.dismissSheet()
            assertEquals(DiscardAsk.CLOSE, sut.sheet?.discardAsk)
            sut.keepEditing()
            sut.setCardDay(today)
            assertNull(sut.sheet?.day)
            sut.dismissSheet()

            assertNull(sut.sheet)
        }

    @Test
    fun `given the window, then today is its last day and an earlier birth day its first`() {
        val window = EntryDateWindow.of(false, HomeStub.niko, HomeStub.today, ZoneOffset.UTC)
        val long = EntryDateWindow.of(true, HomeStub.niko, HomeStub.today, ZoneOffset.UTC)

        assertEquals(EntryDateWindow(birth, today), window)
        assertTrue(long.earliestDay == null && long.latestDay == today)
    }
}
