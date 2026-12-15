package app.dadsaga.presentation.film.view

import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.dadsaga.designsystem.AdaptiveStack
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.PrimaryButton
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.film.SagaFilmMade
import app.dadsaga.presentation.film.SagaFilmSave
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.text
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The made film (ADR-0037 §4, ADR-0123 §3): it plays at once, with a play or pause button and a position under it;
 * sharing and saving to the gallery are offered only here, next to it. The film and what goes with it scroll together,
 * so at the largest text sizes nothing is left behind a film that fills the first screen.
 */
@Composable
internal fun SagaFilmPlayerView(
    made: SagaFilmMade,
    actions: SagaFilmActions,
    modifier: Modifier = Modifier,
) {
    val player = rememberSagaFilmPlayerState(made.file)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val (filmWidth, filmHeight) =
            SagaFilmPlayerLayout.filmSize(
                aspectRatio = made.format.aspectRatio,
                width = maxWidth.value,
                height = maxHeight.value,
                margin = DSSpacing.m.toFloat(),
                readableWidth = ReadableWidth.value,
            )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Film(player, Modifier.padding(top = DSSpacing.m.dp).size(filmWidth.dp, filmHeight.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    Modifier.widthIn(max = ReadableWidth).fillMaxWidth().padding(DSSpacing.m.dp),
                    verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Controls(player)
                    PrimaryButton(made.shareTitle.text(), onClick = { actions.share(made) })
                    FilledTonalButton(
                        onClick = actions::saveToGallery,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = made.save == SagaFilmSave.Idle || made.save is SagaFilmSave.Failed,
                    ) {
                        Icon(painterResource(R.drawable.symbol_photo_library), contentDescription = null)
                        Text(
                            made.saveTitle.text(),
                            Modifier.padding(start = DSSpacing.s.dp),
                            style = DSFont.headline.style,
                            textAlign = TextAlign.Center,
                        )
                    }
                    SaveLine(made.save)
                    Text(
                        made.note.text(),
                        style = DSFont.subheadline.style,
                        color = DSColor.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = actions::makeAnother) {
                        Text(made.anotherTitle.text(), style = DSFont.body.style)
                    }
                }
            }
        }
    }
}

/** The film on its texture, clipped to the tile's corners; "can't be played here" in its place when it fails. */
@Composable
private fun Film(
    player: SagaFilmPlayerState,
    modifier: Modifier,
) {
    // Not the file name: "DadSaga-Nikos" read aloud says nothing the sheet doesn't.
    val description = Strings.sagaFilm.text()
    Box(
        modifier
            .clip(DSShape.tile)
            .background(DSColor.textPrimary.copy(alpha = FILM_GROUND_ALPHA))
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (player.failed) {
            Text(
                Strings.filmCantPlay.text(),
                Modifier.padding(DSSpacing.m.dp),
                style = DSFont.subheadline.style,
                color = DSColor.background,
                textAlign = TextAlign.Center,
            )
        } else {
            AndroidView(
                factory = { context ->
                    TextureView(context).apply { surfaceTextureListener = SurfaceListener(player) }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Makes the player on the texture once it is there, and lets it go with it. */
private class SurfaceListener(
    private val player: SagaFilmPlayerState,
) : TextureView.SurfaceTextureListener {
    override fun onSurfaceTextureAvailable(
        surface: SurfaceTexture,
        width: Int,
        height: Int,
    ) = player.attach(surface)

    override fun onSurfaceTextureSizeChanged(
        surface: SurfaceTexture,
        width: Int,
        height: Int,
    ) = Unit

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        player.release()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
}

/** Play or pause, then where the film is: "0:32 of 1:31" for TalkBack. */
@Composable
private fun Controls(player: SagaFilmPlayerState) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val position = dragging?.roundToInt() ?: player.position
    val positionText = Strings.filmPositionOf(time(position), time(player.duration)).text()
    val positionLabel = Strings.filmPosition.text()
    AdaptiveStack(spacing = DSSpacing.s.dp, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }, enabled = player.isPrepared) {
            Icon(
                painterResource(
                    if (player.isPlaying) R.drawable.symbol_pause_fill else R.drawable.symbol_play_arrow_fill,
                ),
                contentDescription = (if (player.isPlaying) Strings.pauseTheFilm else Strings.playTheFilm).text(),
                tint = DSColor.accent,
            )
        }
        Row(
            Modifier.fillRest(),
            horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Slider(
                value = position.toFloat(),
                onValueChange = {
                    dragging = it
                    player.seek(it.roundToInt(), exact = false)
                },
                onValueChangeFinished = {
                    dragging?.let { player.seek(it.roundToInt()) }
                    dragging = null
                },
                valueRange = 0f..maxOf(1, player.duration).toFloat(),
                enabled = player.isPrepared,
                modifier =
                    Modifier.weight(1f).semantics {
                        contentDescription = positionLabel
                        stateDescription = positionText
                    },
            )
            Text(
                time(position).text(),
                style = DSFont.caption.style,
                color = DSColor.textSecondary,
            )
        }
    }
}

/** Saving to the gallery: a ring while it saves, then what happened, said by TalkBack as it changes. */
@Composable
private fun SaveLine(save: SagaFilmSave) {
    val message =
        when (save) {
            SagaFilmSave.Idle, SagaFilmSave.Saving -> null
            is SagaFilmSave.Saved -> save.message
            is SagaFilmSave.Failed -> save.message
        }
    Box(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        if (save == SagaFilmSave.Saving) {
            CircularProgressIndicator(Modifier.size(DSFont.body.lineHeight()), color = DSColor.accent)
        }
        message?.let {
            Text(
                it.text(),
                style = DSFont.subheadline.style,
                color = DSColor.textPrimary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** "1:31": minutes and seconds, the same in both languages. */
private fun time(milliseconds: Int): LocalizedText {
    val seconds = milliseconds / MILLISECONDS_IN_SECOND
    return LocalizedText.Verbatim(
        String.format(Locale.ROOT, "%d:%02d", seconds / SECONDS_IN_MINUTE, seconds % SECONDS_IN_MINUTE),
    )
}

private const val MILLISECONDS_IN_SECOND = 1000
private const val SECONDS_IN_MINUTE = 60

/** Behind the film until its first frame: a dark tile on light ground, a light one on dark. */
private const val FILM_GROUND_ALPHA = 0.9f
