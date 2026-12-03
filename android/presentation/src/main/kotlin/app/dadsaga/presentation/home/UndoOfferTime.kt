package app.dadsaga.presentation.home

import android.content.Context
import android.view.accessibility.AccessibilityManager
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * How long "Saved · Undo" stays (ADR-0100 §4): iOS's 6 seconds, 15 with TalkBack, and never less than the phone's own
 * accessibility timeout ("Time to take action"), which `AccessibilityManager.getRecommendedTimeoutMillis` gives for a
 * control with an icon and text.
 */
object UndoOfferTime {
    val STANDARD: Duration = 6.seconds
    val WITH_TALKBACK: Duration = 15.seconds

    /**
     * The rule, pure.
     *
     * @param touchExploration TalkBack, or another service that explores by touch, is on.
     * @param recommended the phone's timeout for a time in milliseconds, at least that time.
     */
    fun of(
        touchExploration: Boolean,
        recommended: (Int) -> Int,
    ): Duration {
        val base = if (touchExploration) WITH_TALKBACK else STANDARD
        return maxOf(base, recommended(base.inWholeMilliseconds.toInt()).milliseconds)
    }

    /** The rule over the phone's accessibility settings, read at each offer, so a change meanwhile counts. */
    fun reader(context: Context): () -> Duration {
        val manager = context.getSystemService(AccessibilityManager::class.java)
        return {
            of(manager.isTouchExplorationEnabled) {
                manager.getRecommendedTimeoutMillis(
                    it,
                    AccessibilityManager.FLAG_CONTENT_ICONS or
                        AccessibilityManager.FLAG_CONTENT_TEXT or
                        AccessibilityManager.FLAG_CONTENT_CONTROLS,
                )
            }
        }
    }
}
