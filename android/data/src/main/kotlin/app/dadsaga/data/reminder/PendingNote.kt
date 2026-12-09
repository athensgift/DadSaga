package app.dadsaga.data.reminder

import android.content.Intent

/**
 * One weekly note as its alarm carries it (ADR-0111 §5): written when the notes are scheduled, shown as it is when the
 * alarm goes off, so the receiver opens no database.
 *
 * @property index 0 to 3: the alarm's request code and the notification's id.
 * @property link `AppLink.url`, which a tap will open from 3.2 (ADR-0111 §9).
 * @property dueMillis when it is due, the epoch's milliseconds.
 */
data class PendingNote(
    val index: Int,
    val title: String,
    val body: String,
    val link: String,
    val dueMillis: Long,
) {
    /**
     * Whether a week has passed since it was due at [nowMillis]: a clock set forward fires every alarm it passed at
     * once, and only a note less than a week late is shown, so at most one (ADR-0006: no catch-up notes). A late
     * inexact alarm is shown.
     */
    fun isPast(nowMillis: Long): Boolean = nowMillis >= dueMillis + WEEK_MILLIS

    /** The alarm's intent with this note as its extras. */
    fun putInto(intent: Intent): Intent =
        intent
            .putExtra(EXTRA_INDEX, index)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_BODY, body)
            .putExtra(EXTRA_LINK, link)
            .putExtra(EXTRA_DUE, dueMillis)

    companion object {
        /** The action of a note's alarm; the system's broadcasts have their own. */
        const val ACTION_NOTE_DUE = "app.dadsaga.action.WEEKLY_NOTE_DUE"

        /** The link, in the alarm's extras and in the tap's intent, which 3.2 reads (ADR-0111 §9). */
        const val EXTRA_LINK = "app.dadsaga.extra.LINK"
        private const val EXTRA_INDEX = "app.dadsaga.extra.INDEX"
        private const val EXTRA_TITLE = "app.dadsaga.extra.TITLE"
        private const val EXTRA_BODY = "app.dadsaga.extra.BODY"
        private const val EXTRA_DUE = "app.dadsaga.extra.DUE"
        private const val WEEK_MILLIS = 7L * 24 * 60 * 60 * 1000

        /** The note an alarm carries; `null` when its extras are incomplete, which shows nothing. */
        fun from(intent: Intent): PendingNote? {
            val index = intent.getIntExtra(EXTRA_INDEX, -1).takeIf { it in 0 until AlarmPort.SLOTS }
            val texts = listOf(EXTRA_TITLE, EXTRA_BODY, EXTRA_LINK).map(intent::getStringExtra)
            val due = intent.getLongExtra(EXTRA_DUE, -1L)
            if (index == null || due < 0 || texts.any { it == null }) return null
            val (title, body, link) = texts.requireNoNulls()
            return PendingNote(index, title, body, link, due)
        }
    }
}
