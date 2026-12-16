package app.dadsaga.presentation.root

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.presentation.R
import app.dadsaga.presentation.film.SagaFilmSheetHost
import app.dadsaga.presentation.film.view.SagaFilmSheetRoute
import app.dadsaga.presentation.home.HomeRoute
import app.dadsaga.presentation.home.HomeViewModel
import app.dadsaga.presentation.map.MapRoute
import app.dadsaga.presentation.map.MapViewModel
import app.dadsaga.presentation.onboarding.OnboardingRoute
import app.dadsaga.presentation.onboarding.OnboardingViewModel
import app.dadsaga.presentation.settings.SettingsRoute
import app.dadsaga.presentation.settings.SettingsViewModel
import app.dadsaga.presentation.shared.LocalLinksOpened
import app.dadsaga.presentation.shared.text
import app.dadsaga.presentation.timeline.TimelineRoute
import app.dadsaga.presentation.timeline.TimelineViewModel
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The root's screen with its view model (ADR-0096 §3): it collects the state with the lifecycle, and each time the
 * screen starts again after a stop it tells the view model, which reads again only from the calm screen.
 *
 * @param onboardingFactory builds onboarding's view model in the root's onboarding session (ADR-0097 §5).
 * @param tabs build the tabs' view models in the root's tabs session.
 * @param film the film sheet, drawn over the tabs while they show (ADR-0123 §1); `null` for none.
 */
@Composable
fun RootRoute(
    viewModel: RootViewModel,
    onboardingFactory: ViewModelProvider.Factory,
    tabs: TabFactories,
    film: SagaFilmSheetHost? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val linksOpened by viewModel.linksOpened.collectAsStateWithLifecycle()
    // Only a start that follows a stop, as iOS's `onChange(of: scenePhase)`: never the first start or a recreation,
    // which would read again a store that has just failed and log it twice.
    val stopped = remember { AtomicBoolean(false) }
    LifecycleStartEffect(viewModel) {
        if (stopped.getAndSet(false)) viewModel.onForeground()
        onStopOrDispose { stopped.set(true) }
    }
    CompositionLocalProvider(LocalLinksOpened provides linksOpened) {
        RootScreen(
            state = state,
            windowSize = LocalWindowInfo.current.containerDpSize,
            onRetry = viewModel::retry,
            onSelect = viewModel::select,
            onBackToAdventure = viewModel::backToAdventure,
            onboardingContent = { Onboarding(viewModel, onboardingFactory) },
            tabContent = { item ->
                when (item.tab) {
                    RootTab.ADVENTURE -> Home(viewModel, tabs.home)
                    RootTab.TIMELINE -> Timeline(viewModel, tabs.timeline)
                    RootTab.MAP -> MapTab(viewModel, tabs.map)
                    RootTab.SETTINGS -> Settings(viewModel, tabs.settings)
                }
            },
        )
        if (film != null && state is RootViewState.Home) SagaFilmSheetRoute(film)
    }
}

/**
 * Home's view model from the root's tabs session, made on first ask and kept across recreations while the root shows
 * the tabs. Nothing is drawn when the root has no session to give (ADR-0098 §2).
 */
@Composable
private fun Home(
    root: RootViewModel,
    factory: ViewModelProvider.Factory,
) {
    val session = remember(root) { root.tabsSession() } ?: return
    val home = remember(session) { ViewModelProvider.create(session, factory)[HomeViewModel::class] }
    HomeRoute(home)
}

/** The timeline's view model from the root's tabs session, as home's (ADR-0105 §5). */
@Composable
private fun Timeline(
    root: RootViewModel,
    factory: ViewModelProvider.Factory,
) {
    val session = remember(root) { root.tabsSession() } ?: return
    val timeline = remember(session) { ViewModelProvider.create(session, factory)[TimelineViewModel::class] }
    TimelineRoute(timeline)
}

/** The map's view model from the root's tabs session, as home's; a world chosen goes to Adventure (ADR-0106 §4). */
@Composable
private fun MapTab(
    root: RootViewModel,
    factory: ViewModelProvider.Factory,
) {
    val session = remember(root) { root.tabsSession() } ?: return
    val map = remember(session) { ViewModelProvider.create(session, factory)[MapViewModel::class] }
    MapRoute(map, root::backToAdventure)
}

/**
 * Settings' view model from the root's tabs session, as home's: the page open in it stays open across a tab switch
 * and a recreation (ADR-0108 §4, §7).
 */
@Composable
private fun Settings(
    root: RootViewModel,
    factory: ViewModelProvider.Factory,
) {
    val session = remember(root) { root.tabsSession() } ?: return
    val settings = remember(session) { ViewModelProvider.create(session, factory)[SettingsViewModel::class] }
    SettingsRoute(settings)
}

/**
 * Onboarding's view model from the root's session, made on first ask and kept across recreations until onboarding
 * finishes. Nothing is drawn once the root has left onboarding and has no session to give (ADR-0097 §5).
 */
@Composable
private fun Onboarding(
    root: RootViewModel,
    factory: ViewModelProvider.Factory,
) {
    val session = remember(root) { root.onboardingSession() } ?: return
    val onboarding = remember(session) { ViewModelProvider.create(session, factory)[OnboardingViewModel::class] }
    OnboardingRoute(onboarding)
}

/**
 * Onboarding, the four tabs or the calm screen (ADR-0096 §5); the ground alone while loading, under the system's
 * splash on a cold start. [windowSize] chooses the bar or the rail, a parameter so tests set it; [onboardingContent]
 * is a slot, so tests pass a stub (ADR-0097 §5).
 */
@Suppress("LongParameterList") // The state, the window, the view model's three actions and the two slots.
@Composable
fun RootScreen(
    state: RootViewState,
    windowSize: DpSize,
    onRetry: () -> Unit,
    onSelect: (RootTab) -> Unit,
    onBackToAdventure: () -> Unit,
    onboardingContent: @Composable () -> Unit,
    tabContent: @Composable (RootTabItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        RootViewState.Loading -> {
            Box(modifier.fillMaxSize().background(DSColor.background))
        }

        RootViewState.Onboarding -> {
            Box(modifier.fillMaxSize()) { onboardingContent() }
        }

        // A new generation, after an import, builds every tab, its view model and its saved state anew (ADR-0109 §9).
        is RootViewState.Home -> {
            key(state.generation) { HomeTabs(state, windowSize, onSelect, onBackToAdventure, tabContent, modifier) }
        }

        is RootViewState.Unavailable -> {
            StoreUnavailableScreen(state, onRetry, modifier)
        }
    }
}

/**
 * The four tabs in a bar or a rail, with the theme's roles and no colour of their own (ADR-0092 §3). Labels always
 * show, on one line; no badge, count or dot (ADR-0006). Each tab keeps its saved state, a scroll for instance, across
 * a switch, a recreation and a change between the bar and the rail. Back from another tab returns to Adventure; on
 * Adventure it leaves the app. While the tabs are held (a copy at work, ADR-0109 §9) each item is disabled; nothing is
 * hidden.
 */
@Suppress("LongParameterList") // RootScreen's, less what the calm screen takes.
@Composable
private fun HomeTabs(
    state: RootViewState.Home,
    windowSize: DpSize,
    onSelect: (RootTab) -> Unit,
    onBackToAdventure: () -> Unit,
    tabContent: @Composable (RootTabItem) -> Unit,
    modifier: Modifier,
) {
    val holder = rememberSaveableStateHolder()
    BackHandler(enabled = state.selectedTab != RootTab.ADVENTURE, onBack = onBackToAdventure)
    val selected = state.tabs.first { it.tab == state.selectedTab }
    val isRail =
        RootNavigationLayout.of(windowSize.width.value, windowSize.height.value) == RootNavigationLayout.RAIL
    // The tab is drawn from one place in both layouts: what it saves is kept under its place in the composition, so a
    // place for each layout would lose it when the window passes from one to the other.
    Row(modifier.fillMaxSize()) {
        if (isRail) {
            NavigationRail {
                state.tabs.forEach { item ->
                    val isSelected = item.tab == state.selectedTab
                    NavigationRailItem(
                        selected = isSelected,
                        onClick = { onSelect(item.tab) },
                        icon = { TabIcon(item.tab.icon(isSelected)) },
                        enabled = !state.tabsHeld,
                        label = { TabLabel(item) },
                    )
                }
            }
        }
        Scaffold(
            // The rail took the start inset; the content's safe area mustn't add it again.
            if (isRail) {
                Modifier
                    .weight(1f)
                    .consumeWindowInsets(NavigationRailDefaults.windowInsets.only(WindowInsetsSides.Start))
            } else {
                Modifier.weight(1f)
            },
            bottomBar = {
                if (!isRail) {
                    NavigationBar {
                        state.tabs.forEach { item ->
                            val isSelected = item.tab == state.selectedTab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { onSelect(item.tab) },
                                icon = { TabIcon(item.tab.icon(isSelected)) },
                                enabled = !state.tabsHeld,
                                label = { TabLabel(item) },
                            )
                        }
                    }
                }
            },
            // Beside the rail the tab has the whole height and takes the other insets itself.
            contentWindowInsets = if (isRail) WindowInsets() else ScaffoldDefaults.contentWindowInsets,
        ) { padding ->
            Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
                holder.SaveableStateProvider(selected.tab) { tabContent(selected) }
            }
        }
    }
}

/** Decorative: the label names the tab for TalkBack. */
@Composable
private fun TabIcon(
    @DrawableRes icon: Int,
) {
    Icon(painterResource(icon), contentDescription = null)
}

/**
 * On one line, at the bar's own size grown by the font scale as far as the item's width allows, and never smaller than
 * at a font scale of 1, inside a small margin: a label is kept whole rather than cut, at the largest scale too
 * (ADR-0124).
 */
@Composable
private fun TabLabel(item: RootTabItem) {
    val size = LocalTextStyle.current.fontSize
    val unscaled = size / LocalDensity.current.fontScale.coerceAtLeast(1f)
    Text(
        item.title.text(),
        // A margin on each side, so a label grown to its item's width doesn't touch the window's edge or its neighbour.
        Modifier.padding(horizontal = DSSpacing.xs.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = unscaled, maxFontSize = size),
    )
}

/**
 * Material Symbols Rounded (ADR-0096 §5), filled when selected as Material does. `escalator_warning` and `history`
 * are drawn the same filled or not.
 */
@DrawableRes
internal fun RootTab.icon(selected: Boolean): Int =
    when (this) {
        RootTab.ADVENTURE -> R.drawable.symbol_escalator_warning
        RootTab.MAP -> if (selected) R.drawable.symbol_map_fill else R.drawable.symbol_map
        RootTab.TIMELINE -> R.drawable.symbol_history
        RootTab.SETTINGS -> if (selected) R.drawable.symbol_settings_fill else R.drawable.symbol_settings
    }
