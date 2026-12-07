package app.dadsaga.presentation.timeline

import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.HomeStub
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** When the timeline can't be read, iOS's `TimelineViewModelTests+Loading`. */
@OptIn(ExperimentalCoroutinesApi::class)
class TimelineLoadingTests {
    private val rig = TimelineRig(HomeStub.family)
    private val failure = TimelineViewState.Failed(Strings.theTimelineFailedToLoad, Strings.tryAgain)

    @Test
    fun `given a loaded timeline, when loading it again fails, then it stays as it was`() =
        runTest {
            val sut = timeline(rig)
            rig.log.failReadsFromNowOn()

            rig.leave()
            rig.appear()
            runCurrent()

            assertEquals(3, sut.items.size)
        }

    @Test
    fun `given an entry edited or deleted, when it can't be read again, then it says so, not the old entry`() =
        runTest {
            val sut = timeline(rig)
            val quest = sut.row(TimelineItem.Kind.QUEST)
            sut.edit(quest.id)
            rig.log.failReadsFromNowOn()

            sut.noteChanged("γέλασε πολύ")
            sut.saveJournal()
            runCurrent()
            assertEquals(failure, sut.state.value)

            rig.log.readAgain()
            sut.retry()
            runCurrent()
            assertNull(sut.editor)
            assertEquals(
                LocalizedText.Verbatim("γέλασε πολύ"),
                (sut.row(TimelineItem.Kind.QUEST).subtitle as LocalizedText.Joined).parts.last(),
            )

            rig.log.failReadsFromNowOn()
            sut.confirmDeletion(quest.id)
            runCurrent()
            assertEquals(failure, sut.state.value)
        }

    @Test
    fun `given the timeline never loaded, when trying again works, then it shows`() =
        runTest {
            rig.log.failReadsFromNowOn()
            val sut = timeline(rig)
            assertEquals(failure, sut.state.value)

            rig.log.readAgain()
            sut.retry()
            runCurrent()

            assertEquals(3, sut.items.size)
        }
}
