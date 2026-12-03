package app.dadsaga.presentation.home

import java.util.UUID

/** What home's screen does (ADR-0098 §3, ADR-0099 §4), so its device tests pass a recorder. */
interface HomeActions {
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

    /** The sheet's close, Back, the scrim or a swipe: ignored while it saves. */
    fun dismissSheet()

    /** "I did it!" on a quest's sheet. */
    fun completeSelectedQuest()

    /** "We made it through!" on a boss's sheet not recorded yet. */
    fun defeatSelectedBoss()

    /** "When life changes" opened or closed by the dad. */
    fun setSituationalOpen(open: Boolean)
}
