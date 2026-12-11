package app.dadsaga.presentation.film.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.lineHeight
import app.dadsaga.designsystem.style
import app.dadsaga.presentation.R
import app.dadsaga.presentation.film.SagaFilmMaking
import app.dadsaga.presentation.film.SagaFilmViewState
import app.dadsaga.presentation.shared.ContentUnavailableContent
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.appLocale
import app.dadsaga.presentation.shared.text
import java.text.NumberFormat

/**
 * The film sheet's body by its state (ADR-0037 §4), iOS's `SagaFilmSheet.content`: a ring while loading, "Try again"
 * when the film can't be read, the choices, the film being made, then the film.
 *
 * @param reduceMotion animations off as they are now, read at the tap (ADR-0095).
 */
@Composable
internal fun SagaFilmSheet(
    state: SagaFilmViewState,
    actions: SagaFilmActions,
    reduceMotion: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    when (state) {
        SagaFilmViewState.Loading -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = DSColor.accent)
            }
        }

        is SagaFilmViewState.Unavailable -> {
            Column(
                modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(DSSpacing.l.dp),
                verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ContentUnavailableContent(
                    painterResource(R.drawable.symbol_movie),
                    state.notice.message.text(),
                    action = {
                        FilledTonalButton(onClick = actions::reload) {
                            Text(state.notice.actionTitle.text(), style = DSFont.body.style)
                        }
                    },
                )
            }
        }

        is SagaFilmViewState.Ready -> {
            SagaFilmChoicesView(state.setup, actions, reduceMotion, modifier)
        }

        is SagaFilmViewState.Making -> {
            SagaFilmProgressView(state.making, actions::cancel, modifier)
        }

        is SagaFilmViewState.Made -> {
            SagaFilmPlayerView(state.made, actions, modifier)
        }
    }
}

/** The film being made: how far, in the app's language, and Cancel (iOS's `SagaFilmProgress`). */
@Composable
internal fun SagaFilmProgressView(
    making: SagaFilmMaking,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = making.title.text()
    val percent = NumberFormat.getPercentInstance(appLocale()).format(making.progress)
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(DSSpacing.l.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.l.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = ReadableWidth).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.l.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painterResource(R.drawable.symbol_movie),
                contentDescription = null,
                modifier = Modifier.size(DSFont.largeTitle.lineHeight()),
                tint = DSColor.accent,
            )
            Column(
                Modifier.fillMaxWidth().clearAndSetSemantics {
                    contentDescription = title
                    stateDescription = percent
                    progressBarRangeInfo = ProgressBarRangeInfo(making.progress.toFloat(), 0f..1f)
                },
                verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
            ) {
                Text(title, style = DSFont.headline.style, color = DSColor.textPrimary)
                LinearProgressIndicator(
                    progress = { making.progress.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                    color = DSColor.accent,
                )
                Text(percent, style = DSFont.subheadline.style, color = DSColor.textSecondary)
            }
            Text(
                making.note.text(),
                style = DSFont.subheadline.style,
                color = DSColor.textSecondary,
                textAlign = TextAlign.Center,
            )
            FilledTonalButton(onClick = onCancel) {
                Text(making.cancelTitle.text(), style = DSFont.body.style)
            }
        }
    }
}
