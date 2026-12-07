package app.dadsaga.presentation.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ChildPicker
import app.dadsaga.presentation.shared.ContentUnavailable
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.ScreenForegroundEffect
import app.dadsaga.presentation.shared.text

/**
 * The map with its view model (ADR-0106 §6): the state collected with the lifecycle; a start after a stop for the
 * background reads again, as home's.
 *
 * @param onWorldChosen goes to Adventure once a world was chosen (`RootViewModel.backToAdventure`).
 */
@Composable
fun MapRoute(
    viewModel: MapViewModel,
    onWorldChosen: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ScreenForegroundEffect(viewModel, viewModel::screenStarted, viewModel::screenStopped)
    MapScreen(state, viewModel, onWorldChosen)
}

/**
 * The map, stateless (ADR-0106 §6): a progress ring while it loads, the error with "Try again", or one column at most
 * [ReadableWidth] wide and centred on every window: the large title, the child's name and age or the picker with
 * several children, then every world as a stop on the path. A tap chooses the world, then goes to Adventure, in that
 * order, so home reads the world chosen.
 */
@Composable
fun MapScreen(
    state: MapViewState,
    actions: MapActions,
    onWorldChosen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        MapViewState.Loading -> {
            Box(modifier.fillMaxSize().background(DSColor.background), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is MapViewState.Failed -> {
            ContentUnavailable(painterResource(R.drawable.symbol_warning), state.message.text(), modifier) {
                FilledTonalButton(onClick = actions::retry) { Text(state.retry.text()) }
            }
        }

        is MapViewState.Loaded -> {
            if (state.awaitsChoice) {
                Box(modifier.fillMaxSize().background(DSColor.background))
            } else {
                WorldMap(state.content, actions, onWorldChosen, modifier)
            }
        }
    }
}

@Composable
private fun WorldMap(
    content: MapContent,
    actions: MapActions,
    onWorldChosen: () -> Unit,
    modifier: Modifier,
) {
    val item =
        Modifier
            .widthIn(max = ReadableWidth + (DSSpacing.m * 2).dp)
            .fillMaxWidth()
            .padding(horizontal = DSSpacing.m.dp)
    LazyColumn(
        modifier
            .fillMaxSize()
            .background(DSColor.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        state = rememberLazyListState(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "title") {
            // iOS's large title, which scrolls away with the column here.
            Text(
                Strings.worldMap.text(),
                item.padding(top = DSSpacing.m.dp, bottom = DSSpacing.s.dp).semantics { heading() },
                style = DSFont.largeTitle.style,
                color = DSColor.textPrimary,
            )
        }
        content.subtitle?.let { subtitle ->
            item(key = "subtitle") {
                Text(
                    subtitle.text(),
                    item.padding(bottom = DSSpacing.m.dp),
                    style = DSFont.subheadline.style,
                    color = DSColor.textSecondary,
                )
            }
        }
        if (content.childTabs.isNotEmpty()) {
            item(key = "picker") {
                ChildPicker(
                    content.childTabs,
                    content.selectedChildID,
                    content.selectedChildLine,
                    actions::selectChild,
                    item,
                )
            }
        }
        itemsIndexed(content.stops, key = { _, stop -> stop.id }) { index, stop ->
            WorldStopRow(
                stop,
                isLast = index == content.stops.lastIndex,
                onTap = {
                    actions.choose(stop.id)
                    onWorldChosen()
                },
                item,
            )
        }
        item(key = "end") { Box(Modifier.padding(bottom = DSSpacing.l.dp)) }
    }
}
