package app.dadsaga.presentation.timeline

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.designsystem.AdaptiveStack
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ContentUnavailable
import app.dadsaga.presentation.shared.ContentUnavailableContent
import app.dadsaga.presentation.shared.PhotoLoader
import app.dadsaga.presentation.shared.PhotoSource
import app.dadsaga.presentation.shared.PhotoViewer
import app.dadsaga.presentation.shared.PhotoViewerContent
import app.dadsaga.presentation.shared.PhotoViewerRequest
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.rememberPhotoViewerRequest
import app.dadsaga.presentation.shared.text
import java.util.UUID

/** The timeline with its view model (ADR-0105 §5): the state collected with the lifecycle. */
@Composable
fun TimelineRoute(viewModel: TimelineViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TimelineScreen(state, viewModel, viewModel.photoLoader)
}

/**
 * The timeline, stateless (ADR-0105 §5): a progress ring while it loads, the error with "Try again", or one column at
 * most [ReadableWidth] wide and centred: the large title, the filter with several children, then each month on the
 * chronology line with its entries, newest first. Over it, an entry's editor, "Delete from the timeline?" and a
 * deletion's failure. No XP, count or streak anywhere (ADR-0006). No "Make a film" until 4.4b (§8).
 *
 * @param photos reads the stored photos the rows and the editor show (ADR-0103 §9).
 */
@Composable
fun TimelineScreen(
    state: TimelineViewState,
    actions: TimelineActions,
    photos: PhotoLoader,
    modifier: Modifier = Modifier,
) {
    when (state) {
        TimelineViewState.Loading -> {
            Box(modifier.fillMaxSize().background(DSColor.background), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is TimelineViewState.Failed -> {
            ContentUnavailable(painterResource(R.drawable.symbol_warning), state.message.text(), modifier) {
                FilledTonalButton(onClick = actions::retry) { Text(state.retry.text()) }
            }
        }

        is TimelineViewState.Loaded -> {
            Timeline(state.content, actions, photos, modifier)
            TimelineEditorHost(state.editor, state.isSaving, photos, actions)
            state.deletion?.let { DeletionQuestion(it, actions) }
            // A failed save or delete in the editor is said there instead.
            if (state.editor == null) state.alert?.let { DeletionFailed(it.text(), actions::dismissAlert) }
        }
    }
}

@Composable
private fun Timeline(
    content: TimelineContent,
    actions: TimelineActions,
    photos: PhotoLoader,
    modifier: Modifier,
) {
    // The rows' photos open over the list, where no editor is open; the editor has its own viewer (ADR-0103 §12).
    var viewing by rememberPhotoViewerRequest()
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
            // iOS's large title, which scrolls away with the column here; "Make a film" is its toolbar button, beside
            // it, under it at the largest text sizes.
            AdaptiveStack(DSSpacing.s.dp, item.padding(top = DSSpacing.m.dp, bottom = DSSpacing.s.dp)) {
                Text(
                    Strings.timeline.text(),
                    Modifier.fillRest().semantics { heading() },
                    style = DSFont.largeTitle.style,
                    color = DSColor.textPrimary,
                )
                content.filmTitle?.let { title ->
                    TextButton(onClick = actions::makeFilm) {
                        Icon(painterResource(R.drawable.symbol_movie), contentDescription = null)
                        Text(title.text(), Modifier.padding(start = DSSpacing.xs.dp), style = DSFont.subheadline.style)
                    }
                }
            }
        }
        if (content.filters.isNotEmpty()) {
            item(key = "filters") { Filters(content, actions::select, item.padding(bottom = DSSpacing.s.dp)) }
        }
        if (content.sections.isEmpty()) item(key = "empty") { Empty(item.padding(top = DSSpacing.xl.dp)) }
        content.sections.forEachIndexed { index, section ->
            val isLastSection = index == content.sections.lastIndex
            item(key = "month ${section.id}") { MonthNode(section.title.text(), isFirst = index == 0, item) }
            items(section.items, key = { it.id }) { entry ->
                TimelineRow(
                    entry,
                    isLast = isLastSection && entry.id == section.items.last().id,
                    photos,
                    actions,
                    onShowPhotos = { viewing = it },
                    item,
                )
            }
        }
        item(key = "end") { Box(Modifier.padding(bottom = DSSpacing.l.dp)) }
    }
    viewing?.let { request -> RowsViewer(content, request, photos) { viewing = null } }
}

/** A row's photos, titled by its row; a row gone meanwhile (a deletion) closes it. */
@Composable
private fun RowsViewer(
    content: TimelineContent,
    request: PhotoViewerRequest,
    photos: PhotoLoader,
    onClose: () -> Unit,
) {
    val entry = content.sections.flatMap { it.items }.firstOrNull { it.photoIDs == request.keys }
    if (entry == null) {
        LaunchedEffect(request) { onClose() }
    } else {
        PhotoViewer(
            PhotoViewerContent.of(entry.title, request.keys.map { PhotoSource.Stored(it) }, request.startIndex),
            photos,
            onClose = onClose,
        )
    }
}

/** "No memories yet": nothing recorded yet, or nothing for the child chosen. */
@Composable
private fun Empty(modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        ContentUnavailableContent(
            painterResource(R.drawable.symbol_history),
            Strings.noMemoriesYet.text(),
            Strings.timelineEmpty.text(),
        )
    }
}

/** "All", then each child, as home's child picker: the names on one line, no check mark. */
@Composable
private fun Filters(
    content: TimelineContent,
    onSelect: (UUID?) -> Unit,
    modifier: Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier) {
        content.filters.forEachIndexed { index, filter ->
            SegmentedButton(
                selected = filter.id == content.selectedFilter,
                onClick = { onSelect(filter.id) },
                shape = SegmentedButtonDefaults.itemShape(index, content.filters.size),
                icon = {},
                label = { Text(filter.title.text(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

/** "Delete from the timeline?" with what goes with the entry; Cancel, Back or a tap outside keep it. */
@Composable
private fun DeletionQuestion(
    deletion: PendingDeletion,
    actions: TimelineActions,
) {
    AlertDialog(
        onDismissRequest = actions::cancelDeletion,
        title = { Text(deletion.prompt.title.text()) },
        text = { Text(deletion.prompt.message.text()) },
        confirmButton = {
            TextButton(onClick = { actions.confirmDeletion(deletion.id) }) {
                Text(Strings.delete.text(), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = actions::cancelDeletion) { Text(Strings.cancel.text()) } },
    )
}

/** "Couldn't delete. Please try again.", with OK. */
@Composable
private fun DeletionFailed(
    message: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(Strings.ok.text()) } },
    )
}
