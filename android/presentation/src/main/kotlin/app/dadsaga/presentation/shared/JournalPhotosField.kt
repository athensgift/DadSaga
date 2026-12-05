package app.dadsaga.presentation.shared

import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.application.PickedFile
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.IconLabel
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R

/** iOS's photo square in the strip. */
private val SQUARE_SIDE = 64.dp

/** The cover's legendary ring. */
private val COVER_BORDER = 2.5.dp

private val COVER_BADGE = 20.dp

/** The placeholder squares' fill: the legendary tint at 0.2, as a photo's before it loads. */
private const val SQUARE_FILL_OPACITY = 0.2f

/**
 * An entry's photos (ADR-0103 §9), iOS's `JournalPhotosField`: the system picker and the phone's camera app bring them
 * in, the first is the cover, a long press (or TalkBack's actions) makes another the cover or removes it, a tap opens
 * the viewer. While nothing is picked, "Add photos" and "Take a photo"; at five, the limit says so.
 */
@Composable
internal fun JournalPhotosField(
    journal: JournalDraft,
    entry: LocalizedText,
    loader: PhotoLoader,
    actions: JournalActions,
    enabled: Boolean,
    onOpen: (PhotoViewerRequest) -> Unit,
) {
    val photos = journal.photos
    val pick = rememberPhotoPicker(actions)
    CameraLauncher(journal.camera, actions)
    val context = LocalContext.current
    val hasCamera = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    val onPick = { pick(photos.remaining) }
    Column(verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        when {
            !photos.isEmpty -> {
                PhotoStrip(photos, entry, loader, actions, enabled, onOpen) {
                    AddSquare(hasCamera, enabled, onPick = onPick, onTake = actions::takePhoto)
                }
            }

            photos.isLoading -> {
                LoadingSquare()
            }

            else -> {
                NoPhotos(hasCamera, enabled, onPick = onPick, onTake = actions::takePhoto)
            }
        }
        FieldNote(journal)
    }
}

/**
 * The system picker for as many as fit, in the order picked, images only; given the room left. The multiple picker
 * needs room for two, so the last place takes one.
 */
@Composable
private fun rememberPhotoPicker(actions: JournalActions): (Int) -> Unit {
    val act by rememberUpdatedState(actions)
    val pickMany =
        rememberLauncherForActivityResult(PickMultipleVisualMedia(PhotoDrafts.LIMIT)) { uris ->
            act.photosPicked(uris.map { PickedFile(it.toString()) })
        }
    val pickOne =
        rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
            uri?.let { act.photosPicked(listOf(PickedFile(it.toString()))) }
        }
    return { remaining ->
        val images = PickVisualMediaRequest.Builder().setMediaType(PickVisualMedia.ImageOnly)
        when {
            remaining > 1 -> pickMany.launch(images.setMaxItems(remaining).setOrderedSelection(true).build())
            remaining == 1 -> pickOne.launch(images.build())
        }
    }
}

/**
 * Opens the phone's camera app once per shot the draft asks for: a screen made again reads it launched, and its result
 * reaches the launcher registered anew.
 */
@Composable
private fun CameraLauncher(
    request: CameraRequest?,
    actions: JournalActions,
) {
    val act by rememberUpdatedState(actions)
    val take = rememberLauncherForActivityResult(TakePicture()) { saved -> act.cameraClosed(saved) }
    LaunchedEffect(request?.shot?.id) {
        if (request != null && !request.isLaunched) {
            act.cameraLaunched()
            try {
                take.launch(Uri.parse(request.shot.uri))
            } catch (_: ActivityNotFoundException) {
                act.cameraClosed(false)
            }
        }
    }
}

/** The cover, then every photo as a square, then a spinner while more arrive or [addSquare] while there's room. */
@Composable
private fun PhotoStrip(
    photos: PhotoDrafts,
    entry: LocalizedText,
    loader: PhotoLoader,
    actions: JournalActions,
    enabled: Boolean,
    onOpen: (PhotoViewerRequest) -> Unit,
    addSquare: @Composable () -> Unit,
) {
    val open = { index: Int -> onOpen(PhotoViewerRequest(photos.items.map { it.key }, index)) }
    Cover(photos.items.first(), loader, actions, enabled, onTap = { open(0) })
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
    ) {
        photos.items.forEachIndexed { index, draft ->
            // Each square's remembered image follows its photo, not its place, when one is removed or made the cover.
            key(draft.key) {
                val square = PhotoSquareSpec(draft, index, photos.items.size, entry)
                PhotoSquare(square, loader, actions, enabled, onTap = { open(index) })
            }
        }
        when {
            photos.isLoading -> LoadingSquare()
            !photos.isFull -> addSquare()
        }
    }
    if (photos.isFull) {
        Text(Strings.photoLimit(PhotoDrafts.LIMIT).text(), style = DSFont.caption.style, color = DSColor.textSecondary)
    }
}

/** No photo yet: "Add photos" across, and "Take a photo" beside it when the phone has a camera. */
@Composable
private fun NoPhotos(
    hasCamera: Boolean,
    enabled: Boolean,
    onPick: () -> Unit,
    onTake: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(onClick = onPick, Modifier.weight(1f), enabled = enabled) {
            IconLabel(
                Strings.addPhotos.text(),
                painterResource(R.drawable.symbol_add_photo_alternate),
                LocalContentColor.current,
                font = DSFont.body,
            )
        }
        if (hasCamera) {
            FilledTonalIconButton(onClick = onTake, enabled = enabled) {
                Icon(painterResource(R.drawable.symbol_photo_camera), contentDescription = Strings.takeAPhoto.text())
            }
        }
    }
}

/**
 * The cover, whole, with its menu at the bottom end. Hidden from TalkBack: the strip's first square is the cover too,
 * with the same actions.
 */
@Composable
private fun Cover(
    cover: PhotoDraft,
    loader: PhotoLoader,
    actions: JournalActions,
    enabled: Boolean,
    onTap: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        WholePhoto(cover.source, loader, Modifier.clip(DSShape.card).clickable(onClick = onTap))
        Box(Modifier.align(Alignment.BottomEnd).padding(DSSpacing.s.dp)) {
            IconButton(
                onClick = { menu = true },
                enabled = enabled,
                modifier = Modifier.background(DSColor.photoLabelGround, CircleShape),
            ) {
                Icon(painterResource(R.drawable.symbol_more_horiz), contentDescription = null, tint = DSColor.onPhoto)
            }
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                RemoveItem {
                    menu = false
                    actions.removePhoto(cover.key)
                }
            }
        }
    }
}

/** Where a photo sits in the strip, and the entry it belongs to: what its label says. */
private class PhotoSquareSpec(
    val draft: PhotoDraft,
    val index: Int,
    val count: Int,
    val entry: LocalizedText,
) {
    val isCover: Boolean get() = index == 0

    /** "Photo 1 of 3, First steps, Cover". */
    val label: LocalizedText
        get() =
            LocalizedText.Joined(
                listOf(Strings.photoOf(index + 1, count), entry) + if (isCover) listOf(Strings.cover) else emptyList(),
                ", ",
            )
}

/** One photo in the strip: a tap opens it, a long press offers "Make cover" and "Remove", as TalkBack's actions do. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoSquare(
    square: PhotoSquareSpec,
    loader: PhotoLoader,
    actions: JournalActions,
    enabled: Boolean,
    onTap: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val ring = if (square.isCover) Modifier.border(COVER_BORDER, DSColor.legendary, DSShape.tile) else Modifier
    Box {
        Box(
            Modifier
                .size(SQUARE_SIDE)
                .clip(DSShape.tile)
                .then(ring)
                .squareSemantics(square.label.text(), photoActions(square, actions).takeIf { enabled })
                .combinedClickable(
                    role = Role.Button,
                    onLongClick = if (enabled) ({ menu = true }) else null,
                    onClick = onTap,
                ),
        ) {
            SquarePhoto(square.draft.source, loader, Modifier.size(SQUARE_SIDE))
            if (square.isCover) CoverBadge(Modifier.align(Alignment.TopStart))
        }
        DropdownMenu(menu, onDismissRequest = { menu = false }) {
            photoActions(square, actions).forEach { (label, act) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = { Icon(painterResource(act.icon), contentDescription = null) },
                    onClick = {
                        menu = false
                        act.run()
                    },
                )
            }
        }
    }
}

/** One thing a photo's menu does: its symbol and what it runs. */
private class PhotoAction(
    val icon: Int,
    val run: () -> Unit,
)

/** "Make cover" (not on the cover) and "Remove", by their labels: the menu's items and TalkBack's actions alike. */
@Composable
private fun photoActions(
    square: PhotoSquareSpec,
    actions: JournalActions,
): List<Pair<String, PhotoAction>> {
    val key = square.draft.key
    val remove = Strings.remove.text() to PhotoAction(R.drawable.symbol_delete) { actions.removePhoto(key) }
    if (square.isCover) return listOf(remove)
    return listOf(Strings.makeCover.text() to PhotoAction(R.drawable.symbol_star) { actions.makeCover(key) }, remove)
}

/** The square's label, and its menu's actions for TalkBack while the sheet doesn't save. */
private fun Modifier.squareSemantics(
    label: String,
    actions: List<Pair<String, PhotoAction>>?,
): Modifier =
    semantics {
        contentDescription = label
        if (actions != null) {
            customActions =
                actions.map { (name, act) ->
                    CustomAccessibilityAction(name) {
                        act.run()
                        true
                    }
                }
        }
    }

/** The cover's star, on the legendary tint. */
@Composable
private fun CoverBadge(modifier: Modifier) {
    Box(
        modifier
            .padding(DSSpacing.xs.dp)
            .size(COVER_BADGE)
            .background(DSColor.legendary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.symbol_star_fill),
            contentDescription = null,
            Modifier.size(COVER_BADGE - DSSpacing.xs.dp),
            tint = DSColor.onTint,
        )
    }
}

@Composable
private fun RemoveItem(onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(Strings.remove.text()) },
        leadingIcon = { Icon(painterResource(R.drawable.symbol_delete), contentDescription = null) },
        onClick = onClick,
    )
}

/** Photos on their way from the picker or the camera. */
@Composable
private fun LoadingSquare() {
    Box(
        Modifier
            .size(SQUARE_SIDE)
            .background(DSColor.legendary.copy(alpha = SQUARE_FILL_OPACITY), DSShape.tile),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(Modifier.size(DSSpacing.l.dp), color = DSColor.legendary)
    }
}

/** "+" after the photos: the picker straight, or a menu with the camera when the phone has one. */
@Composable
private fun AddSquare(
    hasCamera: Boolean,
    enabled: Boolean,
    onPick: () -> Unit,
    onTake: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val description = Strings.addPhotos.text()
    Box {
        Box(
            Modifier
                .size(SQUARE_SIDE)
                .clip(DSShape.tile)
                .background(DSColor.legendary.copy(alpha = SQUARE_FILL_OPACITY))
                .clickable(enabled = enabled, role = Role.Button) { if (hasCamera) menu = true else onPick() }
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.symbol_add), contentDescription = null, tint = DSColor.legendary)
        }
        DropdownMenu(menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(Strings.addPhotos.text()) },
                leadingIcon = { Icon(painterResource(R.drawable.symbol_photo_library), contentDescription = null) },
                onClick = {
                    menu = false
                    onPick()
                },
            )
            DropdownMenuItem(
                text = { Text(Strings.takeAPhoto.text()) },
                leadingIcon = { Icon(painterResource(R.drawable.symbol_photo_camera), contentDescription = null) },
                onClick = {
                    menu = false
                    onTake()
                },
            )
        }
    }
}

/** What went wrong with the last photos, said once politely, as iOS posts an announcement. */
@Composable
private fun FieldNote(journal: JournalDraft) {
    val note =
        when {
            journal.cameraFailed -> Strings.thatPhotoCouldntBeKept
            journal.unreadCount > 0 -> Strings.photosCouldntBeOpened(journal.unreadCount)
            else -> null
        } ?: return
    Row(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
    ) {
        IconLabel(note.text(), painterResource(R.drawable.symbol_warning), DSColor.textSecondary)
    }
}
