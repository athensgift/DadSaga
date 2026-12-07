package app.dadsaga.presentation.home

import app.dadsaga.application.HomeOverview
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.UnlockRules
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.shared.MomentPageMaker
import app.dadsaga.presentation.shared.bilingual
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * A first's sheet from the overview home last showed (ADR-0104 §1, §2), iOS's `MomentsFormatter.capture`; its page is
 * [MomentPageMaker]'s. Pure.
 */
object HomeMomentMaker {
    /** The firsts offered at the age of the child home shows (ADR-0053 §3), in order, minus those captured. */
    fun firsts(overview: HomeOverview): List<FirstMoment> {
        val captured = overview.moments.capturedFirstIDs(overview.child.id)
        return UnlockRules.firsts(overview.catalog, overview.adventure.age).filter { it.id !in captured }
    }

    /** The grid for a new first, for the child home shows; its id is the sheet's for its whole life. */
    fun capture(
        overview: HomeOverview,
        id: String = UUID.randomUUID().toString(),
    ): MomentCapture =
        MomentCapture(
            id = id,
            childID = overview.child.id,
            title = LocalizedText.Verbatim(overview.child.name),
            step = MomentStep.Choice(firsts(overview).map { MomentOption(it.id, it.emoji, it.title.bilingual()) }),
        )

    /**
     * A recorded first of the child home shows, opened at its page as the sheet's root; `null` when it isn't one (gone
     * meanwhile, or another child's).
     */
    fun edit(
        overview: HomeOverview,
        momentID: UUID,
        now: Instant,
        zone: ZoneId,
        id: String = UUID.randomUUID().toString(),
    ): MomentCapture? {
        val child = overview.child
        val moment = overview.moments.moments(child.id).firstOrNull { it.eventID == momentID } ?: return null
        return MomentCapture(
            id,
            child.id,
            LocalizedText.Verbatim(child.name),
            MomentStep.Details(MomentPageMaker.recorded(moment, child, now, zone)),
        )
    }
}
