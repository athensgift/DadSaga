package app.dadsaga.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.AdaptiveStack
import app.dadsaga.designsystem.CardTitle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSRadius
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.IconLabel
import app.dadsaga.designsystem.IconTile
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.PhotoLoader
import app.dadsaga.presentation.shared.PhotoThumbnail
import app.dadsaga.presentation.shared.PhotoViewerRequest
import app.dadsaga.presentation.shared.text

/**
 * The selected child's legendary moments (iOS's `MomentsSectionView`, ADR-0098 §7, ADR-0104 §1): the heading with how
 * many are captured, no total (ADR-0020 §4), and the "+" that opens the grid while a first is left to capture; then a
 * gold card per first, newest first, which opens its page, or the empty prompt, which opens the grid.
 *
 * @param onOpen a card's cover tapped: home's viewer opens at its photos.
 */
internal fun LazyListScope.momentsItems(
    moments: Moments,
    itemModifier: Modifier,
    photos: PhotoLoader,
    actions: HomeActions,
    onOpen: (PhotoViewerRequest) -> Unit,
) {
    item(key = "moments") {
        MomentsHeader(moments, actions::startCapture, itemModifier.padding(top = DSSpacing.l.dp))
    }
    if (moments.cards.isEmpty()) {
        item(key = "moments-empty") { EmptyMoments(moments, actions::startCapture, itemModifier) }
    }
    items(moments.cards, key = { "moment-${it.id}" }) { card ->
        MomentCard(
            card,
            photos,
            onClick = { actions.editMoment(card.id) },
            onOpen = onOpen,
            modifier = itemModifier.padding(bottom = DSSpacing.s.dp),
        )
    }
}

@Composable
private fun MomentsHeader(
    moments: Moments,
    onCapture: () -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier.padding(bottom = DSSpacing.s.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
            Text(
                Strings.legendaryMoments.text(),
                Modifier.alignByBaseline().semantics { heading() },
                style = DSFont.title.style,
                color = DSColor.textPrimary,
            )
            Text(
                moments.count.toString(),
                Modifier.alignByBaseline(),
                style = DSFont.caption.style,
                color = DSColor.legendary,
            )
        }
        Spacer(Modifier.weight(1f))
        // Gone, not disabled, when every first offered is captured (ADR-0104 §1).
        if (moments.canCapture) {
            IconButton(onClick = onCapture, modifier = Modifier.size(CAPTURE_SIDE.dp)) {
                Icon(
                    painterResource(R.drawable.symbol_add),
                    contentDescription = Strings.captureAMoment.text(),
                    tint = DSColor.legendary,
                )
            }
        }
    }
}

/** "Capture the first one…" in a dashed gold outline, a button that opens the grid. */
@Composable
private fun EmptyMoments(
    moments: Moments,
    onCapture: () -> Unit,
    modifier: Modifier,
) {
    val outline = DSColor.legendary.copy(alpha = OUTLINE_OPACITY)
    IconLabel(
        moments.emptyText.text(),
        painterResource(R.drawable.symbol_auto_awesome_fill),
        DSColor.textSecondary,
        modifier
            .fillMaxWidth()
            .clip(DSShape.card)
            .clickable(enabled = moments.canCapture, role = Role.Button, onClick = onCapture)
            .drawBehind {
                val width = OUTLINE_WIDTH.dp.toPx()
                drawRoundRect(
                    outline,
                    topLeft =
                        Offset(width / 2, width / 2),
                    size =
                        Size(size.width - width, size.height - width),
                    cornerRadius = CornerRadius(DSRadius.card.dp.toPx()),
                    style =
                        Stroke(
                            width,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH.dp.toPx(), GAP.dp.toPx())),
                        ),
                )
            }.padding(DSSpacing.m.dp),
        font = DSFont.subheadline,
    )
}

/**
 * A captured first as a gold card: its cover, or a star without photos, then "👣 First steps" and its day with the
 * note. One TalkBack button that opens its page, with how many photos and "Show photos" when it has some; a tap on the
 * cover opens them.
 */
@Composable
private fun MomentCard(
    card: MomentCard,
    photos: PhotoLoader,
    onClick: () -> Unit,
    onOpen: (PhotoViewerRequest) -> Unit,
    modifier: Modifier,
) {
    val open = { onOpen(PhotoViewerRequest(card.photoIDs, 0)) }
    val count = card.photoCount?.text()
    val showPhotos = Strings.showPhotos.text()
    AdaptiveStack(
        DSSpacing.m.dp,
        modifier
            .fillMaxWidth()
            .clip(DSShape.card)
            .background(DSColor.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                count?.let { stateDescription = it }
                if (card.photoIDs.isNotEmpty()) {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(showPhotos) {
                                open()
                                true
                            },
                        )
                }
            }.padding(DSSpacing.m.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (card.photoIDs.isEmpty()) {
            IconTile(painterResource(R.drawable.symbol_star_fill), DSColor.legendary)
        } else {
            // Hidden from TalkBack, whose "Show photos" opens them: a tap gesture, not a clickable node.
            PhotoThumbnail(
                card.photoIDs,
                photos,
                Modifier.clearAndSetSemantics {}.pointerInput(card.photoIDs) { detectTapGestures { open() } },
            )
        }
        Column(Modifier.fillRest(), verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp)) {
            CardTitle(card.title.text(), DSColor.legendary)
            Text(card.subtitle.text(), style = DSFont.subheadline.style, color = DSColor.textSecondary)
        }
    }
}

// iOS's dashed outline: the legendary tint at half, 1.5 pt, dashes of 6 and gaps of 4.
private const val OUTLINE_OPACITY = 0.5f
private const val OUTLINE_WIDTH = 1.5f
private const val DASH = 6f
private const val GAP = 4f

/** The "+"'s touch target. */
private const val CAPTURE_SIDE = 48
