package app.dadsaga.presentation.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.AdaptiveStack
import app.dadsaga.designsystem.CardTitle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.scaled
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.PhotoLoader
import app.dadsaga.presentation.shared.PhotoThumbnail
import app.dadsaga.presentation.shared.PhotoViewerRequest
import app.dadsaga.presentation.shared.drawable
import app.dadsaga.presentation.shared.text

/**
 * The column that holds the chronology line and the entry icons, iOS's `TimelineRail`: 36 dp at the default text size,
 * growing with the subheadline as iOS's `@ScaledMetric`, so the line stays centred under the icons.
 */
private const val RAIL_WIDTH = 36

/** The chronology line's width and its opacity over the secondary text colour. */
private const val LINE_WIDTH = 2
private const val LINE_OPACITY = 0.3f

/** A month's dot on the line. */
private const val NODE_SIDE = 10

/** The ring of background around an entry's icon, which cuts the line. */
private const val ICON_RING = 3

@Composable
private fun railWidth(): Dp = scaled(RAIL_WIDTH, DSFont.subheadline)

@Composable
private fun lineColor(): Color = DSColor.textSecondary.copy(alpha = LINE_OPACITY)

/**
 * The chronology line behind a month or a row, centred in the rail, cut at the middle where it starts (the first
 * month) or ends (the last row). Decoration: no TalkBack node.
 */
private fun Modifier.railLine(
    rail: Dp,
    color: Color,
    startsHere: Boolean = false,
    endsHere: Boolean = false,
): Modifier =
    drawBehind {
        val x = rail.toPx() / 2
        val top = if (startsHere) size.height / 2 else 0f
        val bottom = if (endsHere) size.height / 2 else size.height
        if (bottom > top) {
            drawLine(
                color,
                Offset(x, top),
                Offset(x, bottom),
                strokeWidth = LINE_WIDTH.dp.toPx(),
            )
        }
    }

/** A month on the chronology line, iOS's `MonthNode`: a dot on the line and its name beside it, a heading. */
@Composable
internal fun MonthNode(
    title: String,
    isFirst: Boolean,
    modifier: Modifier,
) {
    val rail = railWidth()
    Row(
        modifier
            .railLine(rail, lineColor(), startsHere = isFirst)
            .padding(top = if (isFirst) DSSpacing.s.dp else DSSpacing.l.dp, bottom = DSSpacing.s.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(rail), contentAlignment = Alignment.Center) {
            Box(Modifier.size(NODE_SIDE.dp).background(DSColor.textSecondary, CircleShape))
        }
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = DSFont.headline.style,
            color = DSColor.textSecondary,
        )
    }
}

/**
 * An entry on the line, iOS's `TimelineRow`: its icon in a circle of its kind's tint, then a card with its cover, its
 * title and its subtitle. The card is one TalkBack button that opens the editor, with the photo count as its state and
 * the actions "Show photos" (with photos), "Note and photos" and "Delete"; a long press opens a menu of the last two
 * (ADR-0021 §4). A tap on the cover opens the viewer: a tap gesture, no node of its own.
 */
@Suppress("LongParameterList") // The entry, its place, the photos, the actions, the viewer and the column's modifier.
@Composable
internal fun TimelineRow(
    entry: TimelineItem,
    isLast: Boolean,
    photos: PhotoLoader,
    actions: TimelineActions,
    onShowPhotos: (PhotoViewerRequest) -> Unit,
    modifier: Modifier,
) {
    val rail = railWidth()
    val tint = entry.kind.tint
    Row(
        modifier.railLine(rail, lineColor(), endsHere = isLast).padding(vertical = DSSpacing.xs.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .padding(top = DSSpacing.m.dp)
                .size(rail)
                .border(ICON_RING.dp, DSColor.background, CircleShape)
                .padding(ICON_RING.dp / 2)
                .background(tint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(entry.symbol.drawable),
                contentDescription = null,
                modifier = Modifier.size(DSFont.smallSymbol.lineHeight()),
                tint = DSColor.onTint,
            )
        }
        EntryCard(entry, tint, photos, actions, onShowPhotos, Modifier.weight(1f))
    }
}

@Suppress("LongParameterList") // TimelineRow's, less its place on the line.
@Composable
private fun EntryCard(
    entry: TimelineItem,
    tint: Color,
    photos: PhotoLoader,
    actions: TimelineActions,
    onShowPhotos: (PhotoViewerRequest) -> Unit,
    modifier: Modifier,
) {
    var isMenuShown by rememberSaveable { mutableStateOf(false) }
    val showPhotos = { onShowPhotos(PhotoViewerRequest(entry.photoIDs, 0)) }
    val count = entry.photoCount?.text()
    val accessibilityActions =
        accessibilityActions(
            if (entry.photoIDs.isEmpty()) null else Strings.showPhotos.text() to showPhotos,
            Strings.noteAndPhotos.text() to { actions.edit(entry.id) },
            Strings.delete.text() to { actions.requestDeletion(entry.id) },
        )
    Box(modifier) {
        AdaptiveStack(
            DSSpacing.m.dp,
            Modifier
                .clip(DSShape.card)
                .background(DSColor.surface)
                .combinedClickable(
                    role = Role.Button,
                    onLongClick = { isMenuShown = true },
                    onClick = { actions.edit(entry.id) },
                ).semantics(mergeDescendants = true) {
                    count?.let { stateDescription = it }
                    customActions = accessibilityActions
                }.padding(DSSpacing.m.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (entry.photoIDs.isNotEmpty()) {
                PhotoThumbnail(
                    entry.photoIDs,
                    photos,
                    Modifier.clearAndSetSemantics {}.pointerInput(entry.photoIDs) {
                        // The cover's own gestures: a tap shows the photos, a long press the row's menu, as iOS's.
                        detectTapGestures(onLongPress = { isMenuShown = true }) { showPhotos() }
                    },
                )
            }
            Column(Modifier.fillRest(), verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp)) {
                CardTitle(entry.title.text(), tint)
                Text(entry.subtitle.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary)
            }
        }
        RowMenu(isMenuShown, { isMenuShown = false }, { actions.edit(entry.id) }, { actions.requestDeletion(entry.id) })
    }
}

/** TalkBack's actions on a row, in order; a `null` one is left out. */
private fun accessibilityActions(vararg actions: Pair<String, () -> Unit>?): List<CustomAccessibilityAction> =
    actions.filterNotNull().map { (label, action) ->
        CustomAccessibilityAction(label) {
            action()
            true
        }
    }

/** The long press's menu (ADR-0021 §4): "Note and photos", then "Delete" in the error colour. */
@Composable
private fun RowMenu(
    isShown: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(expanded = isShown, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(Strings.noteAndPhotos.text()) },
            onClick = {
                onDismiss()
                onEdit()
            },
            leadingIcon = { Icon(painterResource(R.drawable.symbol_edit_square), contentDescription = null) },
        )
        DropdownMenuItem(
            text = { Text(Strings.delete.text(), color = MaterialTheme.colorScheme.error) },
            onClick = {
                onDismiss()
                onDelete()
            },
            leadingIcon = {
                Icon(
                    painterResource(R.drawable.symbol_delete),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
        )
    }
}

/** iOS's `TimelineItem.Kind.tint`: the accent for a quest, the boss's colour, gold for a first. */
private val TimelineItem.Kind.tint: Color
    @Composable get() =
        when (this) {
            TimelineItem.Kind.QUEST -> DSColor.accent
            TimelineItem.Kind.BOSS -> DSColor.boss
            TimelineItem.Kind.MOMENT -> DSColor.legendary
        }
