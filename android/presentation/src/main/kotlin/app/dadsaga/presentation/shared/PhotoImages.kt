package app.dadsaga.presentation.shared

import android.graphics.ImageDecoder
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.presentation.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** iOS's placeholder until a photo loads: the legendary tint at 0.2. */
private const val PLACEHOLDER_OPACITY = 0.2f

/**
 * The thumbnail's count badge grows with the font this far, no further, so it stays inside its square; TalkBack reads
 * the count from the row, never from the badge.
 */
private const val BADGE_MAX_FONT_SCALE = 1.3f

/** The blurred copy behind a whole photo, iOS's `WholePhoto` backdrop. */
private val BACKDROP_BLUR = 24.dp

/** A photo as drawn: still loading, gone or unreadable, or decoded. */
internal sealed interface PhotoImage {
    data object Loading : PhotoImage

    data object Missing : PhotoImage

    class Ready(
        val bitmap: ImageBitmap,
    ) : PhotoImage
}

/**
 * [data] decoded with its long side at most [maxPixelSize], never larger than it is (ADR-0103 §9); `null` when it
 * can't be read. Off the main thread. A decoder's runtime failure is `null` too, as `AndroidPhotoCodec`'s: a photo
 * that can't be drawn never takes the screen down.
 */
@Suppress("TooGenericExceptionCaught")
internal suspend fun decodePhoto(
    data: ByteArray,
    maxPixelSize: Int,
): ImageBitmap? =
    withContext(Dispatchers.Default) {
        try {
            ImageDecoder
                .decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(data))) { decoder, info, _ ->
                    val long = max(info.size.width, info.size.height)
                    if (maxPixelSize in 1 until long) {
                        val scale = maxPixelSize.toDouble() / long
                        decoder.setTargetSize(
                            max((info.size.width * scale).roundToInt(), 1),
                            max((info.size.height * scale).roundToInt(), 1),
                        )
                    }
                }.asImageBitmap()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            // ImageDecoder.DecodeException is an IOException.
            null
        } catch (_: RuntimeException) {
            null
        }
    }

/**
 * [source] decoded at [maxPixelSize]: a stored photo through [loader], a draft's bytes as they are, both decoded only
 * as large as drawn, so a preview never holds a full photo. Nothing is read while [maxPixelSize] is 0.
 */
@Composable
internal fun rememberPhoto(
    source: PhotoSource,
    loader: PhotoLoader,
    maxPixelSize: Int,
): PhotoImage {
    val image by produceState<PhotoImage>(PhotoImage.Loading, source, maxPixelSize) {
        // A new photo in the same place (the cover changed) shows the placeholder, not the last one.
        value = PhotoImage.Loading
        if (maxPixelSize <= 0) return@produceState
        val bytes =
            when (source) {
                is PhotoSource.Stored -> loader.execute(source.id, maxPixelSize)
                is PhotoSource.Picked -> source.data
            }
        value = bytes?.let { decodePhoto(it, maxPixelSize) }?.let(PhotoImage::Ready) ?: PhotoImage.Missing
    }
    return image
}

/** A photo filling its frame, cropped: asked for once, large enough for a 16:9 photo (iOS's `SquarePhoto`). */
@Composable
internal fun SquarePhoto(
    source: PhotoSource,
    loader: PhotoLoader,
    modifier: Modifier = Modifier,
) {
    var pixels by remember { mutableIntStateOf(0) }
    val image = rememberPhoto(source, loader, pixels)
    Box(
        modifier.onSizeChanged { size -> if (pixels == 0) pixels = PhotoFill.pixelSize(max(size.width, size.height)) },
        contentAlignment = Alignment.Center,
    ) {
        PhotoContent(image, ContentScale.Crop)
    }
}

/**
 * A whole photo on a sheet, iOS's `WholePhoto`: framed between 4:5 and 16:9 (4:3 while it loads), fitted, over a
 * blurred copy of itself filling the frame. Asked for at the tallest frame's height, its width over 4:5.
 */
@Composable
internal fun WholePhoto(
    source: PhotoSource,
    loader: PhotoLoader,
    modifier: Modifier = Modifier,
) {
    var pixels by remember { mutableIntStateOf(0) }
    val image = rememberPhoto(source, loader, pixels)
    val aspect = (image as? PhotoImage.Ready)?.bitmap?.let { it.width.toFloat() / it.height }
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(WholePhotoFrame.ratio(aspect))
            .clip(DSShape.card)
            .onSizeChanged { size -> if (pixels == 0) pixels = ceil(size.width / WholePhotoFrame.NARROWEST).toInt() },
        contentAlignment = Alignment.Center,
    ) {
        if (image is PhotoImage.Ready) {
            Image(image.bitmap, null, Modifier.fillMaxSize().blur(BACKDROP_BLUR), contentScale = ContentScale.Crop)
        }
        PhotoContent(image, ContentScale.Fit)
    }
}

/**
 * An entry's cover as a small rounded square, with how many photos it has when there are several, iOS's
 * `PhotoThumbnail`. Decorative to TalkBack: the row around it says how many there are.
 */
@Composable
internal fun PhotoThumbnail(
    photoIDs: List<String>,
    loader: PhotoLoader,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    val cover = photoIDs.firstOrNull() ?: return
    Box(modifier.size(size).clip(DSShape.tile)) {
        SquarePhoto(PhotoSource.Stored(cover), loader, Modifier.fillMaxSize())
        if (photoIDs.size > 1) {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, min(density.fontScale, BADGE_MAX_FONT_SCALE)),
            ) {
                // iOS's badge: its font, on a capsule.
                Row(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(DSSpacing.xxs.dp)
                        .background(DSColor.photoLabelGround, CircleShape)
                        .padding(horizontal = DSSpacing.xs.dp, vertical = DSSpacing.xxs.dp),
                    horizontalArrangement = Arrangement.spacedBy(DSSpacing.xxs.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(R.drawable.symbol_filter_none),
                        contentDescription = null,
                        Modifier.size(12.dp),
                        tint = DSColor.onPhoto,
                    )
                    Text("${photoIDs.size}", style = DSFont.badge.style, color = DSColor.onPhoto, maxLines = 1)
                }
            }
        }
    }
}

/** The decoded photo, the placeholder while it loads, or the missing-photo symbol. Decorative: the parent says it. */
@Composable
private fun PhotoContent(
    image: PhotoImage,
    scale: ContentScale,
) {
    when (image) {
        PhotoImage.Loading -> {
            Box(Modifier.fillMaxSize().background(DSColor.legendary.copy(alpha = PLACEHOLDER_OPACITY)))
        }

        PhotoImage.Missing -> {
            Box(
                Modifier.fillMaxSize().background(DSColor.legendary.copy(alpha = PLACEHOLDER_OPACITY)),
                Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.symbol_hide_image),
                    contentDescription = null,
                    tint = DSColor.textSecondary,
                )
            }
        }

        is PhotoImage.Ready -> {
            Image(image.bitmap, contentDescription = null, Modifier.fillMaxSize(), contentScale = scale)
        }
    }
}
