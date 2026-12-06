package app.dadsaga.presentation.home

import app.dadsaga.presentation.shared.JournalActions
import java.time.LocalDate
import java.util.UUID

/**
 * What home's screen does (ADR-0098 §3, ADR-0099 §4, ADR-0100 §1), so its device tests pass a recorder; a sheet's note
 * and photos are [JournalActions] (ADR-0103 §9).
 */
@Suppress("TooManyFunctions") // One per thing the dad does on home and its sheets, as iOS's view calls its view model.
interface HomeActions : JournalActions {
    /** "Try again", after the first read failed. */
    fun retry()

    /** Shows another child's adventure; nothing for the child already shown. */
    fun selectChild(id: UUID)

    /**
     * The screen started again after a stop, or midnight passed while it showed (iOS's `appBecameActive`): reads again,
     * unless a read is under way.
     */
    fun onForeground()

    /** A card's tap: its quest or boss sheet opens, for the child shown. */
    fun selectCard(id: String)

    /**
     * The sheet's close, Back, the scrim or a swipe: ignored while it saves; asks first when something would be lost
     * (ADR-0103 §10).
     */
    fun dismissSheet()

    /**
     * "Discard" on the question: what the way out was going to do, its note, photos and date gone. After Back on a new
     * first's page, the grid shows again; otherwise the sheet closes (ADR-0104 §8).
     */
    fun discardChanges()

    /** "Keep editing", Back or a tap outside the question: it goes, the sheet and its draft stay. */
    fun keepEditing()

    /** "I did it!" on a quest's sheet. */
    fun completeSelectedQuest()

    /** "We made it through!" on a boss's sheet not recorded yet. */
    fun defeatSelectedBoss()

    /** "When life changes" opened or closed by the dad. */
    fun setSituationalOpen(open: Boolean)

    /** A tap on a folded done card: it shows whole until home's visit ends (ADR-0102 §4). */
    fun openDoneCard(id: String)

    /** "Undo" on the bar: takes the last card recorded back whole; nothing while a write is under way. */
    fun undoLastRecord()

    /** "Nice" on the title card: closed for good; nothing while a write is under way. */
    fun closeTitleCard()

    /** The moments' "+" or the empty prompt: the grid of firsts opens, for the child shown. */
    fun startCapture()

    /** A first tapped on the grid: its page opens, dated now. Nothing is recorded until its Save. */
    fun pickFirst(firstID: String)

    /** Back on a new first's page: the grid again, or the question first when something would be lost. */
    fun backToFirsts()

    /** A moment card's tap: the recorded first's page opens, with Delete. */
    fun editMoment(id: UUID)

    /** A day chosen in a first's date row: it wins over every photo's. */
    fun setMomentDay(day: LocalDate)

    /** Save on a first's page: records a new first with its note and photos, or changes a recorded one. */
    fun saveMoment()

    /** Delete, confirmed, on a recorded first's page: it goes with its note and photos. */
    fun deleteMoment()

    /** TalkBack has been given [news] (ADR-0100 §9): each piece is heard once. */
    fun spoke(news: SpokenNews)
}
