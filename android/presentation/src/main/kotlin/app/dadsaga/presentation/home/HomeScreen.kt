package app.dadsaga.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.heroart.HoldingAvatars
import app.dadsaga.presentation.R
import app.dadsaga.presentation.reminder.NotificationPermissionRequest
import app.dadsaga.presentation.shared.ContentUnavailable
import app.dadsaga.presentation.shared.PhotoLoader
import app.dadsaga.presentation.shared.PhotoSource
import app.dadsaga.presentation.shared.PhotoViewer
import app.dadsaga.presentation.shared.PhotoViewerContent
import app.dadsaga.presentation.shared.PhotoViewerRequest
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.ScreenForegroundEffect
import app.dadsaga.presentation.shared.rememberPhotoViewerRequest
import app.dadsaga.presentation.shared.text
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import kotlin.time.toKotlinDuration

/**
 * Home with its view model (ADR-0098 §7): the state collected with the lifecycle; a start after a stop for the
 * background reads again, as iOS's coming back to the app, and each midnight while home is started reads the new day.
 */
@Composable
fun HomeRoute(viewModel: HomeViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    ScreenForegroundEffect(viewModel, viewModel::screenStarted, viewModel::screenStopped)
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(untilNextDay(Instant.now(), ZoneId.systemDefault()).toKotlinDuration())
                viewModel.onForeground()
            }
        }
    }
    NotificationPermissionRequest(
        (state as? HomeViewState.Loaded)?.asksForNotifications == true,
        onAsked = viewModel::notificationsAsked,
        onAnswered = viewModel::permissionAnswered,
    )
    HomeScreen(state, viewModel, viewModel.photoLoader)
}

/**
 * Home, stateless (ADR-0098 §7): the ground while loading, the error with "Try again", or one column on every window,
 * at most [ReadableWidth] wide and centred: the hero's title, his panel, a new title's card or the reminder's offer,
 * the adventure and the firsts; and the sheet of a card the dad opened (ADR-0099 §5). Over the list, what a card just
 * grew, and the news TalkBack reads; under it, "Saved · Undo" in its own room (ADR-0100 §6). Its scroll is saved, so it
 * outlives a switch of tab and a recreation.
 *
 * @param photos reads the stored photos a sheet shows (ADR-0103 §9).
 */
@Composable
fun HomeScreen(
    state: HomeViewState,
    actions: HomeActions,
    photos: PhotoLoader,
    modifier: Modifier = Modifier,
) {
    when (state) {
        HomeViewState.Loading -> {
            Ground(modifier)
        }

        is HomeViewState.Failed -> {
            ContentUnavailable(painterResource(R.drawable.symbol_warning), state.message.text(), modifier) {
                FilledTonalButton(onClick = actions::retry) { Text(state.retry.text()) }
            }
        }

        is HomeViewState.Loaded -> {
            if (state.awaitsChoice) Ground(modifier) else Home(state, actions, photos, modifier)
            HomeSheetHost(state.sheet, state.isSaving, photos, actions)
        }
    }
}

/** Home's ground alone, while it reads (ADR-0106, as built). */
@Composable
private fun Ground(modifier: Modifier) {
    Box(modifier.fillMaxSize().background(DSColor.background))
}

@Composable
private fun Home(
    state: HomeViewState.Loaded,
    actions: HomeActions,
    photos: PhotoLoader,
    modifier: Modifier,
) {
    val content = state.content
    // The cards' photos open over home, where no sheet is open.
    var viewing by rememberPhotoViewerRequest()
    // The bar under the list, in its own room, so it never covers the last card or the title card's button
    // (ADR-0059 §3, ADR-0100 §6).
    Column(
        modifier
            .fillMaxSize()
            .background(DSColor.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            HomeList(state, actions, photos) { viewing = it }
            // Centred and fixed over the list, as iOS's overlay over its scroll view.
            CelebrationOverlay(state.celebration)
            HomeNews(state.news, actions::spoke, Modifier.align(Alignment.TopStart))
        }
        UndoBar(state.undo, actions::undoLastRecord)
    }
    viewing?.let { request ->
        // Titled by its card; a card gone meanwhile (an Undo) closes it.
        val card = content.moments.cards.firstOrNull { it.photoIDs == request.keys }
        if (card == null) {
            LaunchedEffect(request) { viewing = null }
        } else {
            PhotoViewer(
                PhotoViewerContent.of(card.title, request.keys.map { PhotoSource.Stored(it) }, request.startIndex),
                photos,
                onClose = { viewing = null },
            )
        }
    }
}

/** Home's list. The family holds its pose while it scrolls, and goes on from it (ADR-0117). */
@Composable
private fun HomeList(
    state: HomeViewState.Loaded,
    actions: HomeActions,
    photos: PhotoLoader,
    onView: (PhotoViewerRequest) -> Unit,
) {
    val content = state.content
    val list = rememberLazyListState()
    val item =
        Modifier
            // ReadableWidth for the content, as iOS's frame(maxWidth: readableWidth).padding(m).
            .widthIn(max = ReadableWidth + (DSSpacing.m * 2).dp)
            .fillMaxWidth()
            .padding(horizontal = DSSpacing.m.dp)
    HoldingAvatars({ list.isScrollInProgress }) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "title") {
                // iOS's large title, which scrolls away with the column here.
                Text(
                    content.heroTitle.text(),
                    item.padding(top = DSSpacing.m.dp).semantics { heading() },
                    style = DSFont.largeTitle.style,
                    color = DSColor.textPrimary,
                )
            }
            item(key = "hero") {
                HeroPanel(
                    content,
                    state.celebration?.id,
                    actions::selectChild,
                    item.padding(bottom = DSSpacing.l.dp),
                )
            }
            adventureItems(state, actions, item)
            momentsItems(content.moments, item, photos, actions, onView)
            item(key = "end") { Box(Modifier.padding(bottom = DSSpacing.m.dp)) }
        }
    }
}
