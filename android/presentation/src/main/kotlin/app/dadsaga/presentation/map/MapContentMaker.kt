package app.dadsaga.presentation.map

import app.dadsaga.application.HomeOverview
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.ChildChoiceMaker
import app.dadsaga.presentation.shared.SagaTexts
import app.dadsaga.presentation.shared.bilingual

/** Home's one query as the map shows it (ADR-0106 §4): iOS's `makeWorldMap`. Pure. */
object MapContentMaker {
    /** [shownID] is the world home shows: the overview's, or one chosen since that the map marks before it reads. */
    fun make(
        overview: HomeOverview,
        shownID: String? = overview.shownWorld?.id,
    ): MapContent {
        val adventure = overview.adventure
        val reached = adventure.reachedWorlds.map { it.id }.toSet()
        val currentID = adventure.currentWorld?.id
        val tabs = ChildChoiceMaker.tabs(overview)
        val childLine = ChildChoiceMaker.line(overview)
        return MapContent(
            subtitle = if (tabs.isEmpty()) childLine else null,
            childTabs = tabs,
            selectedChildID = overview.child.id,
            selectedChildLine = if (tabs.isEmpty()) null else childLine,
            stops =
                overview.catalog.worlds.map { world ->
                    val status =
                        when (world.id) {
                            currentID -> WorldStatus.CURRENT
                            in reached -> WorldStatus.VISITED
                            else -> WorldStatus.AHEAD
                        }
                    val done = overview.progress.progress(world, overview.catalog, overview.child.id)
                    val hasDone = done.questsDone + done.bossesDone > 0
                    val isShown = world.id == shownID
                    WorldStop(
                        id = world.id,
                        number = world.order,
                        title = world.title.bilingual(),
                        tagline = world.tagline.bilingual(),
                        ageRange = SagaTexts.ageRange(world.span),
                        status = status,
                        idealLine = if (status == WorldStatus.AHEAD) SagaTexts.idealStart(world) else null,
                        progress =
                            if (status != WorldStatus.AHEAD || hasDone) {
                                SagaTexts.worldProgress(done.questsDone, done.bossesDone)
                            } else {
                                null
                            },
                        tag =
                            when {
                                status == WorldStatus.CURRENT -> Strings.youAreHere
                                isShown -> Strings.showingNow
                                else -> null
                            },
                        isShown = isShown,
                    )
                },
        )
    }
}
