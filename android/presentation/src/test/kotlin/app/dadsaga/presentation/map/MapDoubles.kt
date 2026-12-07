package app.dadsaga.presentation.map

import app.dadsaga.application.GetHomeOverviewUseCase
import app.dadsaga.presentation.home.HomeStub
import app.dadsaga.presentation.onboarding.childScope
import app.dadsaga.presentation.shared.HomeChoice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

/** The map in a [childScope], shown unless [shown] says otherwise, its first read done. */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.map(
    overview: GetHomeOverviewUseCase,
    choice: HomeChoice = HomeChoice(),
    shown: Flow<Boolean> = MutableStateFlow(true),
    scope: CoroutineScope = childScope(),
): MapViewModel = MapViewModel(MapUseCases(overview), shown, choice, { HomeStub.today }, scope).also { runCurrent() }

/** The map's content; fails the test elsewhere. */
val MapViewModel.mapContent: MapContent
    get() = (state.value as? MapViewState.Loaded)?.content ?: error("Expected the map, got ${state.value}")
