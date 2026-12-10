package app.dadsaga.presentation.shared

import app.dadsaga.application.HomeOverview
import java.util.UUID

/**
 * Which child and which world home shows, shared by home and the map (ADR-0106 §2): the map chooses, home reads. iOS
 * keeps both in home's one presenter; Android's two view models share this one object, which the container holds.
 * Used on the main thread only, as the view models' actions are.
 */
class HomeChoice {
    /** A child and a world, `null` for the first child and the child's current world. */
    data class Selection(
        val childID: UUID? = null,
        val worldID: String? = null,
    )

    /** What the next read asks for. */
    var selection: Selection = Selection()
        private set

    /** What the last read shown brought, which a failed read goes back to. */
    var settled: Selection = Selection()
        private set

    /**
     * Moves on each time the choice changes, chosen or gone back to, not when a read settles it: a read started at an
     * older [version] was overtaken by a choice in either tab, and is dropped (ADR-0106 §2).
     */
    var version = 0
        private set

    /**
     * Chooses [id]'s adventure, in the child's current world. `false` when [id] is already the child chosen: nothing
     * to read.
     */
    fun chooseChild(id: UUID): Boolean {
        if (id == selection.childID) return false
        choose(Selection(childID = id))
        return true
    }

    /**
     * A link names [id]: their adventure in their current world, whatever world was shown (ADR-0023). `false` when
     * that is what is chosen already.
     */
    fun openChild(id: UUID): Boolean {
        val before = version
        choose(Selection(childID = id))
        return version != before
    }

    /**
     * Shows a world of [overview]'s catalog, any of them (ADR-0061 §3). `null`, or the current world, goes back to the
     * current one; a world the catalog doesn't have changes nothing.
     */
    fun showWorld(
        id: String?,
        overview: HomeOverview,
    ) {
        if (id != null && overview.catalog.world(id) == null) return
        val worldID = if (id == overview.adventure.currentWorld?.id) null else id
        choose(Selection(childID = overview.child.id, worldID = worldID))
    }

    /** A read was shown: its child and world are the choice now, and what a later failure goes back to. */
    fun settle(overview: HomeOverview) {
        val worldID = if (overview.isShowingCurrentWorld) null else overview.shownWorld?.id
        selection = Selection(childID = overview.child.id, worldID = worldID)
        settled = selection
    }

    /** A read failed while something was shown: the choice goes back to what is on screen. */
    fun revert() {
        choose(settled)
    }

    /**
     * The saga the choice was about is gone, by a start over or an import (ADR-0106 §8, ADR-0109 §9): the next home
     * asks for the first child in its current world, and a read still on its way is dropped.
     */
    fun reset() {
        settled = Selection()
        selection = Selection()
        version += 1
    }

    private fun choose(next: Selection) {
        if (next == selection) return
        selection = next
        version += 1
    }
}
