package app.dadsaga.presentation.map

import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.shared.ChildTab
import java.util.UUID

/** The map tab (ADR-0106 §4): reading, failed, or every world of the catalog for the child home shows. */
sealed interface MapViewState {
    data object Loading : MapViewState

    data class Failed(
        val message: LocalizedText,
        val retry: LocalizedText,
    ) : MapViewState

    /**
     * @property awaitsChoice home chose another child while the map was away: the content is the child it showed
     *   before, so the screen draws only the ground until the read for the choice ends (ADR-0106, as built).
     */
    data class Loaded(
        val content: MapContent,
        val awaitsChoice: Boolean = false,
    ) : MapViewState
}

/**
 * Every world as a stop on the path, for one child (iOS's `WorldMapContent`). The title, "World map", is read where
 * drawn. No XP, level, count of days, streak or deadline (ADR-0006).
 *
 * @property subtitle one child: "Νίκος · 10 months old"; `null` with several, whom the picker shows instead.
 * @property childTabs one per child when there are several; empty for one child.
 * @property selectedChildLine the selected child's name and age, several children only.
 */
data class MapContent(
    val subtitle: LocalizedText?,
    val childTabs: List<ChildTab>,
    val selectedChildID: UUID,
    val selectedChildLine: LocalizedText?,
    val stops: List<WorldStop>,
)

/**
 * One world on the map, open at any time (ADR-0061 §3), iOS's `WorldMapItem`.
 *
 * @property idealLine when a world ahead is ideal, from its start; `null` for a world reached.
 * @property progress what was kept there, never a total or what is left (ADR-0020); `null` for a world ahead where
 *   nothing was done yet.
 * @property tag "You are here" for the current world, else "Showing now" for the one home shows.
 * @property isShown the world home shows.
 */
data class WorldStop(
    val id: String,
    val number: Int,
    val title: LocalizedText,
    val tagline: LocalizedText,
    val ageRange: LocalizedText,
    val status: WorldStatus,
    val idealLine: LocalizedText?,
    val progress: LocalizedText?,
    val tag: LocalizedText?,
    val isShown: Boolean,
)

/** Where a world stands for the child: the one they are in, one they reached, or one ahead. */
enum class WorldStatus { CURRENT, VISITED, AHEAD }

/** What the map's screen asks of its view model. */
interface MapActions {
    /** Reads again after a failure. */
    fun retry()

    /** Shows another child's map; nothing for the child already shown. */
    fun selectChild(id: UUID)

    /** Chooses the world home shows next (ADR-0106 §4); the screen then goes to Adventure. */
    fun choose(worldID: String)
}
