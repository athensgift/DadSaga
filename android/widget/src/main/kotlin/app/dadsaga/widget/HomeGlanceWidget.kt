package app.dadsaga.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.PreviewSizeMode
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import app.dadsaga.application.AppLink
import app.dadsaga.designsystem.ColorPair
import app.dadsaga.designsystem.DSGround
import app.dadsaga.designsystem.DSText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.ByteBuffer
import java.time.Instant
import java.time.LocalDate

/**
 * What the widget needs from the app (ADR-0114 §5), made by `:app`'s container.
 *
 * @property refreshes raised when what is stored, or the language, may have changed.
 * @property intent what a tap starts: the link's screen, or the app as its icon opens it for `null`.
 * @property onLoaded told of every load, with when to read again after a failed one: it arms the alarms (ADR-0114 §8).
 */
class WidgetDependencies(
    val source: HomeWidgetSource,
    val refreshes: StateFlow<Long>,
    val intent: (Context, AppLink?) -> Intent,
    val onLoaded: (retryAt: Instant?) -> Unit,
)

/**
 * The weekly quest and, in the wider size, the latest legendary moment (ADR-0023, ADR-0114 §5), iOS's `HomeWidget`. It
 * shows and opens; it never records.
 *
 * Glance keeps a widget's session running for a while after an update, and an update within it doesn't run
 * [provideGlance] again. So the choice and the refreshes are read in the composition, which loads again when either
 * changes (ADR-0114 §7).
 *
 * @param dependencies asked for only when a widget is drawn: the system makes the receiver, and this with it, for every
 * broadcast.
 */
class HomeGlanceWidget(
    private val dependencies: (Context) -> WidgetDependencies,
) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(SIZES)
    override val previewSizeMode: PreviewSizeMode = SizeMode.Responsive(SIZES)
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val dependencies = dependencies(context)
        val stored = WidgetChoice.of(getAppWidgetState<Preferences>(context, id))
        val first = dependencies.load(stored, dependencies.refreshes.value)
        val loads = SessionLoads(dependencies, first)
        provideContent {
            val choice = WidgetChoice.of(currentState<Preferences>())
            val refresh by dependencies.refreshes.collectAsState()
            val shown by produceState(first, choice, refresh) {
                value = loads.shown(choice, refresh)
            }
            HomeWidgetView(shown, dependencies.intent)
        }
    }

    /** The widget picker's, from Android 15 (ADR-0114 §9): made-up content, never the family's. */
    override suspend fun providePreview(
        context: Context,
        widgetCategory: Int,
    ) {
        val intent = dependencies(context).intent
        val sample =
            ShownWidget(HomeWidgetPresenter().sample(LocalDate.now()), photo = null, WidgetChoice(), refresh = 0)
        provideContent { HomeWidgetView(sample, intent) }
    }

    /** The widget's own line instead of Glance's English one, in a layout that needs no composition. */
    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable,
    ) {
        Log.e(TAG, "The widget wasn't drawn.", throwable)
        val open =
            PendingIntent.getActivity(
                context,
                0,
                dependencies(context).intent(context, null),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val views = RemoteViews(context.packageName, R.layout.widget_not_drawn)
        val text = Strings.openDadsagaToStartThe.resolve(context.resourcesInAppLanguage())
        views.setTextViewText(R.id.widget_not_drawn_text, text)
        views.setColor(R.id.widget_not_drawn_text, "setTextColor", DSText.primary)
        views.setColor(android.R.id.background, "setBackgroundColor", DSGround.surface)
        views.setOnClickPendingIntent(android.R.id.background, open)
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, views)
    }

    private fun RemoteViews.setColor(
        view: Int,
        method: String,
        pair: ColorPair,
    ) = setColorInt(view, method, OPAQUE or pair.light, OPAQUE or pair.dark)

    companion object {
        private const val TAG = "DadSaga"

        /** About two cells by two, the quest alone, and four by two, the moment beside it. */
        val SMALL = DpSize(110.dp, 110.dp)
        val MEDIUM = DpSize(250.dp, 110.dp)
        private val SIZES = setOf(SMALL, MEDIUM)
    }
}

/**
 * One load, ready to draw.
 *
 * @property refresh the refresh it was read for. After a change of language the content is equal, its texts not
 * resolved yet; this alone has it drawn again.
 */
internal data class ShownWidget(
    val content: HomeWidgetContent,
    val photo: Bitmap?,
    val choice: WidgetChoice,
    val refresh: Long,
)

/**
 * One session's loads. Glance composes the content once for each size, so each size asks for the same choice and
 * refresh: the first reads, and the other gets what it read.
 */
private class SessionLoads(
    private val dependencies: WidgetDependencies,
    private var last: ShownWidget,
) {
    private val turns = Mutex()

    suspend fun shown(
        choice: WidgetChoice,
        refresh: Long,
    ): ShownWidget =
        turns.withLock {
            if (last.choice != choice || last.refresh != refresh) last = dependencies.load(choice, refresh)
            last
        }
}

/** Off the main thread, where Glance composes: the read, and the photo's one decode. */
private suspend fun WidgetDependencies.load(
    choice: WidgetChoice,
    refresh: Long,
): ShownWidget =
    withContext(Dispatchers.Default) {
        val loaded = source.load(choice)
        onLoaded(loaded.retryAt)
        val photo = (loaded.content as? HomeWidgetContent.Tiles)?.moment?.photo
        ShownWidget(loaded.content, photo?.let(::decoded), choice, refresh)
    }

/**
 * The photo upright, at most [HomeWidgetPresenter.PHOTO_MAX_PIXEL_SIZE] on its long side, in memory a launcher can be
 * sent; `null` when it can't be read, and the tile is the one without a photo. `ImageDecoder`, not `BitmapFactory`,
 * which ignores the photo's rotation.
 */
@Suppress("TooGenericExceptionCaught", "SwallowedException") // A decoder's runtime failure is no photo, too.
private fun decoded(photo: WidgetPhoto): Bitmap? =
    try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(photo.jpeg))) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = maxOf(info.size.width, info.size.height)
            if (long > HomeWidgetPresenter.PHOTO_MAX_PIXEL_SIZE) {
                val scale = HomeWidgetPresenter.PHOTO_MAX_PIXEL_SIZE.toDouble() / long
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
            }
        }
    } catch (unreadable: IOException) {
        null
    } catch (failure: RuntimeException) {
        null
    }
