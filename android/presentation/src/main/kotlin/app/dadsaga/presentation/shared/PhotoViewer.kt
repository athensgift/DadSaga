package app.dadsaga.presentation.shared

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.TransformableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import kotlin.math.abs
import kotlin.math.min

/** The longest side the viewer decodes a page at: the shown page and its neighbours only (ADR-0103, Risks). */
private const val PAGE_PIXELS = 2048

/**
 * The viewer's counter and Close: a grey that shows on the black around a photo and on a light photo alike, with a
 * light rim, as iOS's glass does in the dark (ADR-0103 §12).
 */
private val ControlGround = Color(0xE63A3A3C)
private val ControlRim = Color.White.copy(alpha = 0.25f)

/** Behind the status bar and the controls: the status bar's white icons stay legible over a light photo. */
private val TopScrim = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent))

/** How far a vertical drag at scale 1 goes before it closes the viewer on release. */
private val CLOSE_DRAG = 120.dp

/**
 * An entry's photos full screen (ADR-0103 §12), iOS's `PhotoViewer`: on black, one page per photo, swiped across, the
 * counter and Close at the top. A photo pinches or double-taps up to 4x and pans only while zoomed; a vertical drag
 * closes it at 1x, as Back and Close do. TalkBack turns the pages through the pager's own scroll actions.
 */
@Composable
internal fun PhotoViewer(
    content: PhotoViewerContent,
    loader: PhotoLoader,
    onClose: () -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val pager = rememberPagerState(content.startIndex) { content.pages.size }
        var zoomed by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(
                pager,
                Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                userScrollEnabled = !zoomed,
                key = { content.pages[it].id },
            ) { index ->
                val isCurrent = index == pager.currentPage
                ZoomablePage(
                    content.pages[index],
                    loader,
                    isNear = abs(index - pager.currentPage) <= 1,
                    isCurrent = isCurrent,
                    onZoomed = { if (isCurrent) zoomed = it },
                    onClose = onClose,
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(TopScrim)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(DSSpacing.s.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                content.counter(pager.currentPage)?.let { counter ->
                    Text(
                        counter,
                        // TalkBack reads each page's own label ("Photo 2 of 5, …"), so the chip is hidden from it.
                        Modifier
                            .semantics { hideFromAccessibility() }
                            .background(ControlGround, CircleShape)
                            .border(Dp.Hairline, ControlRim, CircleShape)
                            .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.xs.dp),
                        style = DSFont.caption.style,
                        color = DSColor.onPhoto,
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onClose,
                    Modifier.background(ControlGround, CircleShape).border(Dp.Hairline, ControlRim, CircleShape),
                ) {
                    Icon(
                        painterResource(R.drawable.symbol_close),
                        contentDescription = Strings.close.text(),
                        tint = DSColor.onPhoto,
                    )
                }
            }
        }
    }
}

/**
 * A page's zoom and drag (ADR-0103 §12): pinch and double-tap up to 4x, a pan only while zoomed and kept inside the
 * photo, and a vertical drag at 1x that closes the viewer once past [CLOSE_DRAG].
 */
@Stable
private class PageZoom {
    var scale by mutableFloatStateOf(PhotoZoom.MIN)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var drag by mutableFloatStateOf(0f)
        private set
    var viewport by mutableStateOf(Size.Zero)

    /** The decoded photo's size, `null` until it loads. */
    var imageSize by mutableStateOf<Size?>(null)

    /** The photo's size as drawn at 1x, fitted in [viewport]; the viewport itself until it loads. */
    val content: Size get() = imageSize?.let { fittedSize(it, viewport) } ?: viewport

    val isZoomed: Boolean get() = PhotoZoom.isZoomed(scale)

    fun transform(
        zoom: Float,
        pan: Offset,
    ) {
        scale = PhotoZoom.clampScale(scale * zoom)
        offset = PhotoZoom.clampOffset(offset + pan, scale, viewport, content)
    }

    fun doubleTap() {
        scale = PhotoZoom.afterDoubleTap(scale)
        offset = PhotoZoom.clampOffset(offset, scale, viewport, content)
    }

    /** The close drag's state: one for the page's life, so a drag under way survives a recomposition. */
    val dragState = DraggableState { delta -> drag += delta }

    /** The drag ended: `true` when it went far enough to close. */
    fun endDrag(closeDistance: Float): Boolean = (abs(drag) > closeDistance).also { drag = 0f }

    fun reset() {
        scale = PhotoZoom.MIN
        offset = Offset.Zero
    }
}

/**
 * The page's gestures. One finger at 1x is the pager's (a page turn) or the close drag's: the transform claims it only
 * while zoomed, through foundation's `canPan`.
 */
private fun Modifier.pageGestures(
    zoom: PageZoom,
    transform: TransformableState,
    closeDistance: Float,
    onClose: () -> Unit,
): Modifier =
    onSizeChanged { zoom.viewport = Size(it.width.toFloat(), it.height.toFloat()) }
        .transformable(transform, canPan = { zoom.isZoomed })
        .pointerInput(zoom) { detectTapGestures(onDoubleTap = { zoom.doubleTap() }) }
        .draggable(
            zoom.dragState,
            Orientation.Vertical,
            enabled = !zoom.isZoomed,
            onDragStopped = { if (zoom.endDrag(closeDistance)) onClose() },
        )

/**
 * One page: loaded only while it is the page shown or beside it, else let go. Its zoom goes back to 1x once another
 * page shows.
 */
@Composable
private fun ZoomablePage(
    page: PhotoViewerPage,
    loader: PhotoLoader,
    isNear: Boolean,
    isCurrent: Boolean,
    onZoomed: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val image = if (isNear) rememberPhoto(page.source, loader, PAGE_PIXELS) else PhotoImage.Loading
    val zoom = remember { PageZoom() }
    // Written after the composition, never during it.
    SideEffect {
        zoom.imageSize = (image as? PhotoImage.Ready)?.bitmap?.let { Size(it.width.toFloat(), it.height.toFloat()) }
    }
    LaunchedEffect(isCurrent) { if (!isCurrent) zoom.reset() }
    LaunchedEffect(zoom.isZoomed) { onZoomed(zoom.isZoomed) }
    val transform = rememberTransformableState { change, pan, _ -> zoom.transform(change, pan) }
    val closeDistance = with(LocalDensity.current) { CLOSE_DRAG.toPx() }
    val label = page.label.text()
    val missingText = Strings.thisPhotoCantBeShown.text()
    Box(
        Modifier
            .fillMaxSize()
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Image
                if (image is PhotoImage.Missing) stateDescription = missingText
            }.pageGestures(zoom, transform, closeDistance, onClose)
            .graphicsLayer {
                scaleX = zoom.scale
                scaleY = zoom.scale
                translationX = zoom.offset.x
                translationY = zoom.offset.y + zoom.drag
            },
        contentAlignment = Alignment.Center,
    ) {
        PageImage(image, missingText)
    }
}

/** The page's photo, fitted; or what says it can't be shown. */
@Composable
private fun PageImage(
    image: PhotoImage,
    missingText: String,
) {
    when (image) {
        is PhotoImage.Ready -> {
            Image(image.bitmap, contentDescription = null, Modifier.fillMaxSize())
        }

        PhotoImage.Missing -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
            ) {
                Icon(painterResource(R.drawable.symbol_hide_image), contentDescription = null, tint = DSColor.onPhoto)
                Text(missingText, style = DSFont.body.style, color = DSColor.onPhoto, textAlign = TextAlign.Center)
            }
        }

        PhotoImage.Loading -> {
            Unit
        }
    }
}

/** [image] fitted inside [viewport], as drawn at 1x. */
private fun fittedSize(
    image: Size,
    viewport: Size,
): Size {
    if (image.width <= 0f || image.height <= 0f) return viewport
    val fit = min(viewport.width / image.width, viewport.height / image.height)
    return Size(image.width * fit, image.height * fit)
}

/**
 * The request a sheet's viewer keeps over a rotation: which photos, and where it opened. Not after Android ended the
 * app: the draft its keys name is gone with it. Nor once a link opens.
 */
@Composable
internal fun rememberPhotoViewerRequest(): MutableState<PhotoViewerRequest?> =
    rememberUntilLink(PhotoViewerRequest.Saver) { null }
