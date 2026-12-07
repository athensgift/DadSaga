package app.dadsaga.presentation.map

import app.dadsaga.application.GetHomeOverviewUseCase

/** What the map reads (ADR-0106 §4): home's one query. */
class MapUseCases(
    val getOverview: GetHomeOverviewUseCase,
)
