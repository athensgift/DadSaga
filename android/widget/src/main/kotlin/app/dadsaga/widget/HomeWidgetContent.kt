package app.dadsaga.widget

import app.dadsaga.application.AppLink
import app.dadsaga.localization.LocalizedText

/**
 * What the home-screen widget draws (ADR-0023, ADR-0114 §2). Plain values, so the widget's views stay dumb and every
 * state is tested without Glance; the text is resolved where it is drawn.
 */
sealed interface HomeWidgetContent {
    /**
     * The weekly quest and, in the medium size, the latest moment.
     *
     * @property childName only when the family has more than one child.
     */
    data class Tiles(
        val childName: String?,
        val quest: QuestTile,
        val moment: MomentTile,
    ) : HomeWidgetContent

    /** Before onboarding or when the data cannot be read: one line instead of the tiles. */
    data class Message(
        val text: LocalizedText,
    ) : HomeWidgetContent

    /**
     * The weekly quest, or what stands in for it.
     *
     * @property skill the quest's skill, e.g. "Care"; `null` when there is no quest. No XP (ADR-0055 §7).
     * @property doneText "✓ Done this week" when the dad did it with this child this week. Otherwise `null`: nothing is
     * said.
     * @property link `null` opens the app as its icon does; only the sample has none.
     */
    data class QuestTile(
        val header: LocalizedText,
        val title: LocalizedText,
        val skill: LocalizedText?,
        val doneText: LocalizedText?,
        val link: AppLink?,
    )

    /**
     * The latest legendary moment, or a calm line when there is none yet.
     *
     * @property date the day it happened; `null` for the empty state.
     * @property photo only when the moment has one and the dad left photos on.
     * @property link `null` opens the app as its icon does; only the sample has none.
     */
    data class MomentTile(
        val header: LocalizedText,
        val emoji: String,
        val title: LocalizedText,
        val date: LocalizedText?,
        val photo: WidgetPhoto?,
        val link: AppLink?,
    )
}

/** A small JPEG, equal by its bytes, as Swift's `Data` is. */
class WidgetPhoto(
    val jpeg: ByteArray,
) {
    override fun equals(other: Any?): Boolean = other is WidgetPhoto && jpeg.contentEquals(other.jpeg)

    override fun hashCode(): Int = jpeg.contentHashCode()

    override fun toString(): String = "WidgetPhoto(${jpeg.size} bytes)"
}
